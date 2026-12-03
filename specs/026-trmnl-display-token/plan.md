# Implementation Plan: TRMNL Display Token and Redesigned Door Sign

**Branch**: `026-trmnl-display-token` | **Date**: 2026-12-03 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `specs/026-trmnl-display-token/spec.md`; builds on feature 022 (event title) and 024 (neighbors).

## Summary

A per-room display token (hash only, shown once, rotate/revoke) opens a read-only door-sign feed of exactly one room. The door sign (`RoomDisplay`) is redesigned for 800×480 with high contrast, hatching instead of color, neighbor strips and a right-aligned QR code with a short check-in link. For the demo, the backend acts as a TRMNL BYOS server (`/api/setup`, `/api/display`, `/api/log`, image endpoint). A headless-browser sidecar renders the real React sign to a ≤ 90,000-byte 4-gray PNG; devices register themselves, show a setup screen with a friendly ID, and an administrator pairs them with a room's token. Deliverable at the end: German setup guide in `docs/`.

## Technical Context

**Language/Version**: Java 21 / Spring Boot; TypeScript / React 19 (as existing); Node 22 for the render sidecar

**Primary Dependencies**: Existing: Spring Web/Security/JPA, Flyway, zod, Vitest/RTL, axe. New (frontend): a small QR library if none exists (check `package.json`; `qrcode` or `qrcode-generator`, MIT). New (sidecar only): `playwright`, `sharp`. Backend: none new (HTTP client from the JDK, `java.security.MessageDigest`, `SecureRandom`).

**Storage**: PostgreSQL 17; `V22__display_tokens_and_devices.sql` adds `display_token`, `display_device`, `room.check_in_code`. Rendered images are cached in memory (one per room, latest only).

**Testing**: Backend unit + MockMvc/Testcontainers integration (token lifecycle, hash-only storage, isolation between rooms, protocol responses and field types, rate limit, authorization matrix); frontend Vitest/RTL (layout states, title shrink→wrap→ellipsis, QR size/quiet zone, no person data, axe); sidecar render test (800×480, ≤ 90,000 bytes, `image/png`); manual device pass per quickstart.

**Target Platform**: Docker Compose on an internet-reachable host; TRMNL OG (800×480, 2/4 gray)

**Project Type**: Full-stack web application plus one sidecar service

**Performance Goals**: One render per room per refresh interval (default 300 s); repeated requests inside the interval served from cache; render ≤ 5 s.

**Constraints**: No personal data in feed/image; hash-only secrets; constant-shaped 401 for unknown/revoked; rate limiting; times in Europe/Berlin; image ≤ 90,000 bytes; QR ≥ 4 px/module with quiet zone ≥ 2 modules.

**Scale/Scope**: Demo scale (1 room, 1 device) designed for tens of rooms/devices.

## Constitution Check

| Principle / Rule | Status | Validation in this design |
|---|---|---|
| I. Test-First (non-negotiable) | PASS | `tasks.md` puts failing tests before each implementation task, per user story |
| II. Typed, consistent code | PASS | Records/DTOs on the backend, typed feed in TS, zod schema for the feed; sidecar in TypeScript |
| III. Contract-first API | PASS | `contracts/display-api.yaml` defines protocol, feed and admin endpoints before code |
| IV. Secure and data-respecting | PASS | Hash-only secrets, one-room scope, no personal data, rate limiting, constant 401, token never logged, fragment instead of query string; device endpoints explicitly listed in the authorization matrix |
| V. Simplicity and observability | PASS (one justified addition) | No new Java dependency; one sidecar is the minimum for rendering the real layout (research D2); structured log lines for register/pair/revoke (without secrets) |
| Stack constraints | PASS with note | New runtime pieces (sidecar, reverse proxy) are tooling around the existing stack; recorded in Complexity Tracking |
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
    ├── service/DoorSignImageService.java           # sidecar client, cache, filename
    ├── service/DisplayRateLimiter.java
    ├── controller/{TrmnlController,DoorSignController,DisplayAdminController,CheckInShortLinkController}.java
    ├── dto/…                                       # DoorSign, Neighbor, SetupResponse, DisplayResponse, Admin DTOs
    └── config/{SecurityConfig,RoleAccessFilter}    # public device paths, CSRF exclusion
backend/src/test/…                                   # per class, test-first

frontend/src/
├── components/RoomDisplay/…                        # redesign: header, title, QR, neighbors, day strip, footer
├── components/DoorSignQr/…                         # QR with fixed module size + quiet zone
├── pages/DoorSignPage.tsx (route /display/sign)     # fragment token → feed
├── pages/admin/DisplayDevicesPage.tsx + token panel in room admin
└── API/{doorSign,displayAdmin}.ts, types/doorSign.ts

render-sidecar/                                      # Node + Playwright + sharp; Dockerfile; tests
deploy/Caddyfile                                      # HTTPS, static frontend, /api and /c proxy
docker-compose.yml                                    # + render, caddy (profile public)
docs/TRMNL-EINRICHTUNG.md                             # German setup guide (final deliverable)
```

**Structure Decision**: Existing backend/frontend layout plus two new top-level pieces (`render-sidecar/`, `deploy/`). Migration number `V22` (V21 = feature 022).

## Delivery order (maps to tasks)

1. Token lifecycle + admin API (US1 foundation) → 2. feed → 3. redesigned sign + QR + title fitting → 4. BYOS protocol + pairing → 5. sidecar + compose + Caddy → 6. German guide and device walk-through.

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| Render sidecar (Chromium) | Same layout on screen and e-ink | Java drawing duplicates the layout and fonts |
| Caddy service | HTTPS and serving the built SPA publicly | Frontend is only served by Vite today; TRMNL and demo need a public origin |
| `check_in_code` + `/c/{code}` | QR ≥ 4 px/module needs ≤ 29 modules | UUID link gives 41 modules (≈ 3.7 px) |
