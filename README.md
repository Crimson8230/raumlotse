# Raumlotse

Raumlotse is a web application for intelligent seminar and classroom reservation.

The system is designed to integrate with university infrastructure and suggest suitable rooms based on information such as course, number of participants, date, time, and additional requirements.

## Current Status

The project contains a Spring Boot backend with a real persistence layer, a React frontend, a Docker-based PostgreSQL setup, pgAdmin for local database inspection, and Mailpit for local email capture.

Email/password sign-in is available at `/login`. All application API routes require an authenticated session except `GET /api/health` and the CSRF/login bootstrap endpoints. Sessions expire after 30 minutes of inactivity; the browser stores the session in an HttpOnly, same-site cookie. Production must run over HTTPS and set `SESSION_COOKIE_SECURE=true`.

For local Compose use, copy `.env.example` to `.env`, replace every placeholder, and keep `.env` untracked. `AUTH_ATTEMPT_HMAC_KEY` must be a stable base64-encoded secret containing at least 32 random bytes; do not regenerate it on application restart. Local fixture account creation is opt-in through the `local-auth-fixture` Spring profile and requires `AUTH_FIXTURE_EMAIL`, `AUTH_FIXTURE_DISPLAY_NAME`, and `AUTH_FIXTURE_PASSWORD`. It never resets an existing account password. Newly created ordinary accounts start with `VIEWER` and `READ`. Only a newly created local fixture account replaces that default with `ADMIN`; existing accounts and roles changed later (for example via `/admin/users`) are never overwritten. Never enable that profile against production data.

The first feature, **room management**, is implemented: administrators can maintain a catalog of buildings and their floors, an equipment catalog (projector, whiteboard, ...), and rooms (name, floor, seating arrangements with capacities, assigned equipment). Rooms, buildings, floors, and equipment types can each be created, renamed, deactivated/reactivated, and deleted. See [`specs/001-room-management/`](specs/001-room-management/) for the full specification, data model, and API contract.

**Room search** is implemented on the "Räume" page (`/rooms`): signed-in users filter active rooms by minimum/maximum number of persons, building, seating arrangement, equipment from the catalog, barrier-free reachability, and a date/time window that excludes rooms already booked then. Filters are kept in the URL, and a result opened from a time-window search pre-fills the booking form. A room counts as barrier-free reachable if it is on a floor marked as ground floor or in a building with an elevator, unless an administrator marked the room itself as not barrier-free. These three attributes default to `false` for existing data, so no room is reported as barrier-free until an administrator records elevator or ground-floor information. See [`specs/008-room-search-filter/`](specs/008-room-search-filter/).

**Event title** (feature 022): every booking needs a short public title ("Veranstaltung", at most 100 characters, no personal names). Other signed-in users and the door sign see the time window and this title, but never who booked or reserved, notes or attendees; titles of cancelled or expired bookings are not shown to others. Bookings created before the feature have no title and need one when edited. See [`specs/022-public-event-title`](specs/022-public-event-title/spec.md).

**TRMNL door sign** (feature 026): the door sign of a room (`/rooms/:roomId/display`) has a new 800×480 layout without clock or date and can be shown on a TRMNL OG e-ink display. The backend acts as the display's own server (`/api/setup`, `/api/display`, `/api/log`) and draws the picture itself; an administrator pairs the device's friendly ID with a room under `/admin/displays`, and a room's display token (stored as hash only) also opens the sign in a kiosk browser (`/display/sign#token=…`). Only titles are shown, never people. See [`docs/TRMNL-EINRICHTUNG.md`](docs/TRMNL-EINRICHTUNG.md) (setup guide, German), [`docs/UEBERGABE-COMPOSE-TRMNL.md`](docs/UEBERGABE-COMPOSE-TRMNL.md) (deployment changes) and [`specs/026-trmnl-display-token`](specs/026-trmnl-display-token/spec.md).

**Optional booking confirmations** are available per reservation. `Email Notification` starts unchecked on every booking form; only the final checked state requests a confirmation. Omitted and explicit `false` API values remain backward-compatible opt-out. Requested confirmations are stored in a durable database queue and delivered asynchronously, so SMTP failure never rolls back or changes a successful reservation. Local delivery is captured by Mailpit. Spring Mail is kept behind a small gateway so message formatting and failure behavior stay independently testable.

**Room map placement** (`/maps`): administrators upload one PNG/JPEG floor plan per floor (max. 10 MB), place rooms of that floor on it by clicking, move them by dragging (or with the arrow keys), and define named stairs/elevator connections with one point per map so later routes can cross floors. Positions are stored as fractions of the image size, so they stay correct at any zoom level or resolution. All signed-in users can view maps; only administrators can change them. Placing displays on the map, route calculation, and the one-time-code login for displays are separate, later features. See [`specs/012-room-map-placement/`](specs/012-room-map-placement/) and its [API contract](specs/012-room-map-placement/contracts/room-map-api.yaml).

**User view and administration mode**: every signed-in user gets the booking and overview pages (`/`, `/rooms`, `/rooms/:id`, `/maps`, ...). Administration pages live under `/admin/*` (`/admin/locations`, `/admin/rooms/new`, `/admin/rooms/:id/edit`, `/admin/maps`, `/admin/users`) and are only reachable for administrators who switched administration mode on in the navigation; the mode is off after every sign-in and ends with the session. On the server every write request under `/api` requires the ADMIN role unless it is on the short list of user actions (book a room, manage own reservations, device control); reservations can only be read in detail, changed or cancelled by their owner or an administrator. See [`specs/013-user-view-admin-mode`](specs/013-user-view-admin-mode/spec.md).

**On-site check-in** (feature 014): every room has a QR code (shown on the room display `/rooms/:id/display`, printable by administrators from the room page) that opens `/rooms/:id/check-in?method=qr`; the same link with `?method=nfc` can be written onto any NFC tag. The booking owner or an administrator confirms their presence within the check-in window (from 10 minutes before the start, if no other booking of the room is still ongoing, up to 5 minutes after the start; the in-app "Einchecken" action follows the same window), which sets the booking to "In Nutzung" (`ACTIVE`) from that moment on, switches light and ventilation on and unlocks the door. When the booking ends, is completed early or cancelled, light and ventilation are switched off again (the door stays as it is), unless the next booking of the room is already in use. All devices are simulated: commands go through the stub `RoomDeviceGateway` and only the last acknowledged state is stored. The room display shows that state as icons and reads it from the read-only `GET /api/rooms/{roomId}/status`, which future e-ink displays or LED controllers can poll as well. There is no real motion sensor; administrators can press "Bewegung simulieren" on the room display or room page, which records the latest detected presence of the booking in use and changes nothing else. Administrators can change both check-in times (early check-in 0–60 minutes, default 10; grace period 1–30 minutes, default 5, which is also when unattended bookings expire) on `/admin/settings` ("Einstellungen"); changes apply immediately. See [`specs/014-presence-checkin/`](specs/014-presence-checkin/spec.md) and its [API contract](specs/014-presence-checkin/contracts/presence-checkin-api.yaml).

Available backend endpoints:

```text
GET  /api/health

GET    /api/auth/roles          (roles + effective administration mode)
PUT    /api/auth/admin-mode     (administrators only)

GET    /api/rooms
POST   /api/rooms
GET    /api/rooms/search
GET    /api/rooms/search/seating-arrangements
GET    /api/rooms/{roomId}
PUT    /api/rooms/{roomId}
DELETE /api/rooms/{roomId}
POST   /api/rooms/{roomId}/deactivate
POST   /api/rooms/{roomId}/reactivate

GET    /api/buildings
POST   /api/buildings
PUT    /api/buildings/{buildingId}
DELETE /api/buildings/{buildingId}
POST   /api/buildings/{buildingId}/deactivate
POST   /api/buildings/{buildingId}/reactivate
GET    /api/buildings/{buildingId}/floors
POST   /api/buildings/{buildingId}/floors

PUT    /api/floors/{floorId}
DELETE /api/floors/{floorId}
POST   /api/floors/{floorId}/deactivate
POST   /api/floors/{floorId}/reactivate

GET    /api/equipment-types
POST   /api/equipment-types
PUT    /api/equipment-types/{equipmentTypeId}
DELETE /api/equipment-types/{equipmentTypeId}
POST   /api/equipment-types/{equipmentTypeId}/deactivate
POST   /api/equipment-types/{equipmentTypeId}/reactivate

GET    /api/maps
GET    /api/maps/{mapId}
DELETE /api/maps/{mapId}
GET    /api/maps/{mapId}/image
GET    /api/maps/{mapId}/unplaced-rooms
PUT    /api/maps/{mapId}/placements/{roomId}
DELETE /api/maps/{mapId}/placements/{roomId}
GET    /api/path-network                                          # Wegenetz aller Karten + Verbindungsgruppen (für Routing)
GET    /api/maps/{mapId}/path-network                             # Wegenetz einer Karte mit Maßstab, Anbindungen, Prüfung
POST   /api/maps/{mapId}/waypoints
PUT    /api/maps/{mapId}/waypoints/{waypointId}
DELETE /api/maps/{mapId}/waypoints/{waypointId}
POST   /api/maps/{mapId}/segments
DELETE /api/maps/{mapId}/segments/{segmentId}
POST   /api/maps/{mapId}/segments/{segmentId}/split
PUT    /api/maps/{mapId}/reference-segment
DELETE /api/maps/{mapId}/reference-segment
PUT    /api/maps/{mapId}/room-attachments/{roomId}
DELETE /api/maps/{mapId}/room-attachments/{roomId}
PUT    /api/maps/{mapId}/connection-point-attachments/{connectionPointId}
DELETE /api/maps/{mapId}/connection-point-attachments/{connectionPointId}
PUT    /api/floors/{floorId}/map

GET    /api/connections
POST   /api/connections
PUT    /api/connections/{connectionId}
DELETE /api/connections/{connectionId}
PUT    /api/connections/{connectionId}/points/{mapId}
DELETE /api/connections/{connectionId}/points/{mapId}

GET    /api/rooms/{roomId}/check-in                (what an on-site check-in would confirm)
POST   /api/rooms/{roomId}/check-in                (body {"method": "QR" | "NFC"})
GET    /api/rooms/{roomId}/status                  (room status + simulated device states)
POST   /api/admin/rooms/{roomId}/presence-events   (simulated motion sensor, administrators)
GET    /api/admin/check-in-settings                (check-in times, administrators)
PUT    /api/admin/check-in-settings
```

The full, versioned contract (request/response shapes, status codes) lives in [`specs/001-room-management/contracts/openapi.yaml`](specs/001-room-management/contracts/openapi.yaml); the search endpoints are specified in [`specs/008-room-search-filter/contracts/room-search-api.yaml`](specs/008-room-search-filter/contracts/room-search-api.yaml).

`GET /api/health` still returns:

```json
{
  "status": "ok"
}
```

## Tech Stack

### Backend

- Java 21
- Spring Boot
- Spring Web MVC
- Spring Data JPA (Hibernate)
- Flyway (SQL migrations under `backend/src/main/resources/db/migration/`)
- Bean Validation
- Maven
- Testcontainers (PostgreSQL) for integration tests

### Frontend

- React
- TypeScript
- Vite
- React Router
- lucide-react
- Vitest + React Testing Library
- ESLint

### Database

- PostgreSQL 17
- pgAdmin 4

### Infrastructure

- Docker
- Docker Compose

## Requirements

For running the project with Docker:

- Docker
- Docker Compose

For local backend development without Docker:

- Java 21
- Maven or the included Maven Wrapper

For local frontend development:

- Node.js
- npm

## Quick Start

Start the backend services:

```bash
docker compose up --build
```

This starts PostgreSQL, pgAdmin, Mailpit, and the Spring Boot backend.

Start the frontend in a second terminal:

```bash
cd frontend
npm install
npm run dev
```

## Local URLs

```text
Frontend:     http://localhost:5173
Backend:      http://localhost:8080
Health check: http://localhost:8080/api/health
pgAdmin:      http://localhost:8081
Mailpit:      http://localhost:8025
PostgreSQL:   localhost:5432
```

During local frontend development, Vite proxies requests from `/api` to `http://localhost:8080`.

## pgAdmin Login

Use `PGADMIN_DEFAULT_EMAIL` and `PGADMIN_DEFAULT_PASSWORD` from your untracked `.env` file.

The PostgreSQL server is preconfigured in pgAdmin through `docker-config/pgadmin_servers.json`.

## Database Credentials

```text
Database: raumlotse
User:     raumlotse
Password: value of POSTGRES_PASSWORD in your untracked .env
Host:     localhost
Port:     5432
```

Inside Docker, the backend connects to PostgreSQL through the Docker service name:

```text
jdbc:postgresql://db:5432/raumlotse
```

On startup, the backend applies its Flyway migrations automatically against this database (creating the `building`, `floor`, `room`, `seating_arrangement`, and `equipment_type` tables, and seeding the equipment catalog with `Projector` and `Whiteboard`).

## Booking Confirmation Email

Local Compose exposes Mailpit SMTP on `localhost:1025` and its browser UI on `http://localhost:8025`; it does not send mail to the internet. Production must provide `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_SMTP_AUTH`, and `MAIL_SMTP_STARTTLS` as appropriate for its SMTP service. Keep credentials outside tracked files.

SMTP connection/read/write timeouts are finite and configured through `MAIL_CONNECTION_TIMEOUT`, `MAIL_READ_TIMEOUT`, and `MAIL_WRITE_TIMEOUT` for typed validation plus the corresponding `_MS` values for Jakarta Mail. `MAIL_STALE_THRESHOLD` must exceed every SMTP timeout. Polling is bounded by `MAIL_POLL_DELAY` (at most one second) and `MAIL_BATCH_SIZE` (1–100).

The database queue permits one logical confirmation and at most one SMTP submission attempt per opted-in reservation. Failed submissions are terminal and are not retried automatically.

> **Note**: Spring Boot 4.1.1 does **not** auto-configure Flyway (unlike earlier Spring Boot versions — there is no `FlywayAutoConfiguration` on the classpath). Migrations are triggered manually by a `Flyway` bean in `backend/src/main/java/at/mci/igp/raumlotse/config/FlywayConfig.java`. If you ever see a backend error like `relation "..." does not exist`, check that this bean actually ran (look for Flyway log lines on startup) before assuming a connection/port problem — see `specs/001-room-management/research.md` §1 for the full story.

## Backend Development

Run the backend locally from the `backend` directory.

On macOS/Linux:

```bash
cd backend
./mvnw spring-boot:run
```

On Windows:

```bash
cd backend
mvnw.cmd spring-boot:run
```

Run backend tests:

```bash
cd backend
./mvnw test
```

On Windows:

```bash
cd backend
mvnw.cmd test
```

Some tests (names ending in `IntegrationTest`, plus `RaumlotseApplicationTests`) start a real PostgreSQL via [Testcontainers](https://testcontainers.com/) and therefore require Docker to be running. To run only the tests that don't need Docker:

```bash
./mvnw "-Dtest=!*IntegrationTest,!RaumlotseApplicationTests" test
```

## Frontend Development

Run the frontend locally from the `frontend` directory.

```bash
cd frontend
npm install
npm run dev
```

Build the frontend:

```bash
cd frontend
npm run build
```

Run frontend tests:

```bash
cd frontend
npm run test
```

Run frontend linting:

```bash
cd frontend
npm run lint
```

## Project Structure

```text
raumlotse/
+-- backend/                         # Spring Boot backend
|   +-- src/main/java/.../raumlotse/
|   |   +-- config/                   # Manual bean wiring (e.g. FlywayConfig)
|   |   +-- controller/               # REST controllers
|   |   +-- service/                  # Business logic
|   |   +-- repository/               # Spring Data JPA repositories
|   |   +-- domain/                   # JPA entities
|   |   +-- dto/                      # Request/response DTOs
|   |   +-- exception/                # Domain exceptions + GlobalExceptionHandler
|   +-- src/main/resources/
|   |   +-- db/migration/             # Flyway SQL migrations
|   |   +-- application.yaml          # Spring configuration
|   +-- src/test/java/                # Backend tests (unit, MockMvc, Testcontainers)
|   +-- dockerfile                    # Backend Docker image
|   +-- pom.xml                       # Maven project configuration
+-- frontend/                        # React frontend
|   +-- src/
|   |   +-- API/                      # Frontend API clients
|   |   +-- components/               # Reusable UI components (forms, catalogs)
|   |   +-- pages/                    # Route-level pages
|   |   +-- types/                    # Shared TypeScript types
|   |   +-- App.tsx                   # Frontend route setup
|   |   +-- main.tsx                  # React entrypoint
|   +-- package.json                  # Frontend dependencies and scripts
|   +-- vite.config.ts                # Vite + Vitest configuration
+-- specs/001-room-management/       # Feature spec, plan, tasks, data model, API contract
+-- docker-config/
|   +-- pgadmin_servers.json          # pgAdmin server preset
+-- docker-compose.yml                # Local development services
+-- README.md
```

## Docker Services

The Docker Compose setup contains three services:

```text
db       PostgreSQL database
pgadmin  Browser-based database administration
backend  Spring Boot REST API
```

The database container includes a health check, and both pgAdmin and the backend wait until PostgreSQL is ready.

The frontend is currently started separately with Vite during local development.

## Goal

For the project presentation, the application should be publicly accessible so that students can try the room reservation workflow themselves.
