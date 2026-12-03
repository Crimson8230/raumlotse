# Implementation Plan: TRMNL Display Token and Redesigned Door Sign

**Branch**: `026-trmnl-display-token` | **Date**: 2026-12-03 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `specs/026-trmnl-display-token/spec.md`; builds on feature 022 (event title) and 024 (neighbors).

## Summary

A per-room display token (hash only, created automatically on pairing, rotate/revoke) opens a read-only door-sign feed of exactly one room. The door sign (`RoomDisplay`) is redesigned for 800×480 with high contrast, hatching instead of color, no clock/date (so the image changes only with content), neighbor strips and a right-aligned QR code with a short check-in link. For the demo, the backend acts as a TRMNL BYOS server (`/api/setup`, `/api/display`, `/api/log`, image endpoint). The backend draws the sign with Java2D into a ≤ 90,000-byte 4-gray PNG (no new container, no change to the AWS compose file); devices register themselves, show a setup screen with a friendly ID, and an administrator pairs the ID with a room (token created automatically). The refresh interval adapts to the next event start/end. Deliverable at the end: German setup guide in `docs/`.

## Technical Context

**Language/Version**: Java 21 / Spring Boot; TypeScript / React 19 (as existing); no new runtime

**Primary Dependencies**: Existing: Spring Web/Security/JPA, Flyway, zod, Vitest/RTL, axe. New (frontend): a small QR library if none exists (check `package.json`; `qrcode` or `qrcode-generator`, MIT). New (backend): `com.google.zxing:core` (QR, Apache-2.0); fonts Atkinson Hyperlegible/Literata/IBM Plex Mono (OFL) as resources. Java2D, `MessageDigest`, `SecureRandom` from the JDK.

**Storage**: PostgreSQL 17; `V22__display_tokens_and_devices.sql` adds `display_token`, `display_device`, `room.check_in_code`. Rendered images are cached in memory (one per room, latest only).

**Testing**: Backend unit + MockMvc/Testcontainers integration (token lifecycle, hash-only storage, isolation between rooms, protocol responses and field types, rate limit, authorization matrix); frontend Vitest/RTL (layout states, title shrink→wrap→ellipsis, QR size/quiet zone, no person data, axe); render tests (800×480, ≤ 90,000 bytes, `image/png`, golden positions, fonts available in the Docker image); manual device pass per quickstart.

**Target Platform**: Docker Compose on an internet-reachable host; TRMNL OG (800×480, 2/4 gray)

**Project Type**: Full-stack web application (no additional service)

**Performance Goals**: Render only when the sign data changed (cache keyed by data hash); render ≤ 1 s.

**Constraints**: No personal data in feed/image; hash-only secrets; constant-shaped 401 for unknown/revoked; rate limiting; times in Europe/Berlin; image ≤ 90,000 bytes; QR ≥ 4 px/module with quiet zone ≥ 2 modules.

**Scale/Scope**: Demo scale (1 room, 1 device) designed for tens of rooms/devices.

## Constitution Check

| Principle / Rule | Status | Validation in this design |
|---|---|---|
| I. Test-First (non-negotiable) | PASS | `tasks.md` puts failing tests before each implementation task, per user story |
| II. Typed, consistent code | PASS | Records/DTOs on the backend, typed feed in TS, zod schema for the feed |
| III. Contract-first API | PASS | `contracts/display-api.yaml` defines protocol, feed and admin endpoints before code |
| IV. Secure and data-respecting | PASS | Hash-only secrets, one-room scope, no personal data, rate limiting, constant 401, token never logged, fragment instead of query string; device endpoints explicitly listed in the authorization matrix |
| V. Simplicity and observability | PASS (one justified addition) | One new Java dependency (ZXing core); no new service; structured log lines for register/pair/revoke (without secrets) |
| Stack constraints | PASS | Only one library added; recorded in Complexity Tracking |
| Workflow | PASS | Feature branch from `dev` (after 022); CI tests required |

**Post-design re-check**: PASS.

## Project Structure

### Documentation (this feature)

```text
specs/026-trmnl-display-token/
├── plan.md  research.md  data-model.md  quickstart.md
├── contracts/display-api.yaml
├── checklists/requirements.md
└── tasks.md              # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/
├── resources/db/migration/V22__display_tokens_and_devices.sql
└── java/at/mci/igp/raumlotse/
    ├── domain/{DisplayToken,DisplayDevice}.java ; Room.checkInCode
    ├── repository/{DisplayTokenRepository,DisplayDeviceRepository}.java
    ├── service/DisplayTokenService.java            # create/rotate/revoke/verify (hash)
    ├── service/DisplayDeviceService.java           # setup, pairing, telemetry
    ├── service/DoorSignService.java                # feed assembly (022 titles, 024 neighbors)
    ├── service/DoorSignImageService.java           # Java2D rendering, cache, filename
    ├── service/DoorSignRenderer.java               # Java2D drawing, QR, fonts, PNG quantisation
    ├── service/DisplayRateLimiter.java
    ├── controller/{TrmnlController,DoorSignController,DisplayAdminController,CheckInShortLinkController}.java
    ├── dto/…                                       # DoorSign, Neighbor, SetupResponse, DisplayResponse, Admin DTOs
    └── config/{SecurityConfig,RoleAccessFilter}    # public device paths, CSRF exclusion
backend/src/test/…                                   # per class, test-first

frontend/src/
├── components/RoomDisplay/…                        # redesign: header, title, QR, neighbors, day strip, footer
├── components/DoorSignQr/…                         # QR with fixed module size + quiet zone
├── pages/DoorSignPage.tsx (route /display/sign)     # fragment token → feed (browser/kiosk use)
├── pages/admin/DisplayDevicesPage.tsx + token panel in room admin
└── API/{doorSign,displayAdmin}.ts, types/doorSign.ts

backend/src/main/resources/fonts/                       # embedded OFL fonts for the renderer
specs/026-trmnl-display-token/contracts/door-sign-layout.md   # shared layout spec (React + Java)
docs/TRMNL-EINRICHTUNG.md                             # German setup guide (final deliverable)
```

**Structure Decision**: Existing backend/frontend layout; nothing new at top level and no change to the deployment. Migration number `V22` (V21 = feature 022).

## Delivery order (maps to tasks)

1. Token lifecycle + admin API (US1 foundation) → 2. feed → 3. redesigned sign + QR + title fitting → 4. BYOS protocol + pairing by room → 5. Java2D renderer + adaptive refresh → 6. German guide and device walk-through.

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| ZXing core (QR) | Short-link QR with controlled module size in the Java renderer | Hand-written QR encoder: error-prone |
| Java2D renderer next to the React sign | No compose change, low memory on the AWS free tier | Chromium sidecar needs a new container and 300+ MB RAM (research D2); layout drift is limited by a shared layout spec and golden tests |
| `check_in_code` + `/c/{code}` | QR ≥ 4 px/module needs ≤ 29 modules | UUID link gives 41 modules (≈ 3.7 px) |
