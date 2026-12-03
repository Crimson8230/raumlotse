---
description: "Tasks for feature 026 – TRMNL display token and redesigned door sign"
---

# Tasks: TRMNL Display Token and Redesigned Door Sign

**Input**: `specs/026-trmnl-display-token/` (plan.md, spec.md, research.md, data-model.md, contracts/display-api.yaml, contracts/door-sign-layout.md, quickstart.md)

**Tests**: Mandatory (constitution I, test-first): every implementation task is preceded by a failing test task in the same phase. Run `cd backend && ./mvnw -o test` and `cd frontend && npx vitest run && npx tsc -b && npx eslint .`.

**Paths**: backend `backend/src/main/java/at/mci/igp/raumlotse/` (abbrev. `B/`), tests `backend/src/test/java/at/mci/igp/raumlotse/` (`BT/`), frontend `frontend/src/` (`F/`).

## Phase 1: Setup

- [x] T001 Add `com.google.zxing:core` to `backend/pom.xml`; add OFL font files (Atkinson Hyperlegible, Literata, IBM Plex Mono, regular+bold subsets) under `backend/src/main/resources/fonts/` with a `LICENSES.md` note
- [x] T002 [P] Add properties to `backend/src/main/resources/application.properties`: `app.public-base-url`, `display.refresh-seconds=900`, `server.forward-headers-strategy=framework` (HTTPS proxy: real client IP for rate limiting), `display.rate-limit-per-minute=30`; document in README
- [x] T003 [P] Check `frontend/package.json` for a QR library; if none, add `qrcode-generator` (MIT) to `frontend` — **Entfällt: `qrcode` ist bereits im Frontend vorhanden**

## Phase 2: Foundational (blocks all stories)

- [x] T004 Write failing `BT/DisplayMigrationTest.java`: `V22` creates `display_token` (one active token per room via partial unique index), `display_device` (`device_id` unique, `friendly_id` unique), `room.check_in_code` unique nullable; old rooms unaffected
- [x] T005 Create `backend/src/main/resources/db/migration/V22__display_tokens_and_devices.sql` per data-model.md (hash columns `char(64)`)
- [x] T006 [P] Create entities and repositories `B/domain/DisplayToken.java`, `B/domain/DisplayDevice.java`, `Room.checkInCode`, `B/repository/DisplayTokenRepository.java`, `B/repository/DisplayDeviceRepository.java`
- [x] T007 Write failing `BT/service/DisplayTokenServiceTest.java`: secret = 32 random bytes URL-safe; only SHA-256 hex stored; `verify` returns the room for an active token, empty for unknown/revoked; `last_used_at` updated at most once a minute; secret never in `toString`/logs
- [x] T008 Implement `B/service/DisplayTokenService.java` (`ensureActive(roomId)`, `rotate`, `revoke`, `verify`, constant-time comparison)
- [x] T009 Write failing `BT/service/DisplayRateLimiterTest.java` (bucket per key, `Retry-After`, failed-token bucket stricter) and implement `B/service/DisplayRateLimiter.java` (in-memory, injectable `Clock`)
- [x] T010 Write failing security tests in `BT/security/AuthorizationMatrixTest.java` (extend): `/api/setup`, `/api/display`, `/api/display/image/*`, `/api/log`, `/api/door-sign`, `/c/*` reachable without session and without CSRF token but 401 without credentials; `/api/admin/display-devices/**` and `/api/admin/rooms/*/display-token` ADMIN only (403 for others) — **Umgesetzt als Erweiterung von `security/AuthorizationMatrixTest` plus `DoorSignControllerIntegrationTest`/`TrmnlProtocolIntegrationTest`**
- [x] T011 Update `B/config/SecurityConfig.java` and `B/service/RoleAccessFilter.java` (`shouldNotFilter`, CSRF exclusion) for the public device paths; keep deny-by-default for everything else

**Checkpoint**: tokens, rate limiter and public paths exist.

## Phase 3: User Story 3 – Manage display tokens (P2, but needed first by US1)

**Goal**: administrators create, view, rotate, revoke tokens per room. **Independent test**: lifecycle with old token failing at once.

- [x] T012 [P] [US3] Write failing `BT/DisplayTokenAdminIntegrationTest.java`: PUT creates (secret in response once), GET shows status without secret, PUT again rotates (old token → 401 on feed within seconds), DELETE revokes, non-admin 403, unknown room 404, hash-only in DB
- [x] T013 [US3] Implement `B/controller/DisplayAdminController.java` token endpoints + DTOs (`B/dto/DisplayTokenResponse.java`)
- [x] T014 [P] [US3] Write failing frontend tests `F/pages/admin/RoomDisplayTokenPanel.test.tsx`: shows status, "Token erzeugen/erneuern/widerrufen" with confirmation, secret shown once with copy button and warning, hidden after leaving, axe clean
- [x] T015 [US3] Implement `F/API/displayAdmin.ts`, `F/types/displayAdmin.ts`, `F/pages/admin/RoomDisplayTokenPanel.tsx` and mount it in the admin room edit page

## Phase 4: User Story 2 – Redesigned door sign (P1)

**Goal**: new sign on screen (React) and as image (Java2D) from one feed. **Independent test**: feed contents, layout states, no personal data, QR size.

### Feed
- [x] T016 [P] [US2] Write failing `BT/service/DoorSignServiceTest.java`: current/next event with titles (022), titles null → no title, busy periods of the day 08–20 Europe/Berlin, neighbors left/right with status and current/next event title (024), `checkInUrl` ≤ 45 chars from `app.public-base-url` + `/c/<code>`, `nextChangeAt`, **no** `createdBy/reservedFor/note/attendees`, cancelled/expired ignored
- [x] T017 [US2] Implement `B/service/DoorSignService.java`, `B/dto/DoorSignResponse.java` (records per contract), `Room.checkInCode` generation (8 chars, unambiguous alphabet) in `B/service/RoomCheckInCodeService.java`
- [x] T018 [P] [US2] Write failing `BT/DoorSignControllerIntegrationTest.java`: `GET /api/door-sign` with Bearer token returns only that room; token of room A never yields room B; unknown/revoked → identical 401; 429 with `Retry-After`; JSON has no personal fields
- [x] T019 [US2] Implement `B/controller/DoorSignController.java`; keep the existing session endpoint for `/rooms/:roomId/display` returning the same DTO
- [x] T020 [P] [US2] Write failing `BT/CheckInShortLinkIntegrationTest.java`: `/c/{code}` → 302 `/rooms/{id}/check-in`, unknown → 404, rate limited; implement `B/controller/CheckInShortLinkController.java`

### Screen layout (React)
- [x] T021 [P] [US2] Write failing `F/components/DoorSignQr/DoorSignQr.test.tsx`: module size ≥ 4 px, quiet zone ≥ 2 modules, 29 modules for a ≤ 45-char link, aria-label; implement `F/components/DoorSignQr/DoorSignQr.tsx`
- [x] T022 [P] [US2] Write failing `F/components/RoomDisplay/fitTitle.test.ts` (shrink steps → 2-line wrap → ellipsis, per `door-sign-layout.md`) and implement `F/components/RoomDisplay/fitTitle.ts`
- [x] T023 [US2] Rewrite `F/components/RoomDisplay/RoomDisplay.test.tsx` (failing first): header house·floor, **no clock/date/"Stand"**, big room name + right-aligned QR, JETZT block (title, time range; "Belegt" without title; "Frei" without event), Danach line, day strip with hatching and no now marker, neighbor strips (arrow, name, status as text, event title), no person names/notes/device icons/back link/admin controls, axe clean, readable without color (patterns asserted via classes)
- [x] T024 [US2] Implement the redesign in `F/components/RoomDisplay/RoomDisplay.tsx` + `.css` (800×480 board, design tokens only, no color dependence), `F/types/doorSign.ts`, zod parser `F/API/doorSign.ts`
- [x] T025 [P] [US2] Write failing `F/pages/DoorSignPage.test.tsx` and implement `F/pages/DoorSignPage.tsx` (route `/display/sign`, token from URL fragment, feed via Bearer header, clear "nicht autorisiert" state); register route in `F/App.tsx` without app chrome

### Image renderer (Java2D)
- [x] T026 [P] [US2] Write failing `BT/service/DoorSignRendererTest.java`: 800×480, PNG, ≤ 90,000 bytes (worst case: long titles, all busy), only 4 gray levels, falls back to 2 levels when too large, QR modules ≥ 4 px with quiet zone, golden layout decisions (title shrink/wrap/ellipsis identical to `door-sign-layout.md`), hatching present for busy, no clock text
- [x] T027 [US2] Implement `B/service/DoorSignRenderer.java` (fonts from resources, ZXing matrix drawn at integer module size, stepwise title fitting, quantization to 2-bit palette PNG)
- [x] T028 [P] [US2] Write failing `BT/DoorSignRendererDockerTest.java` (renders inside the built backend image; fonts/freetype available); fix `backend/dockerfile` (`apt-get install -y fontconfig libfreetype6`) only if the test fails — **Statt Docker-Test einmalig von Hand geprüft: Das Bild wird im Image `eclipse-temurin:21-jre` identisch gerendert; am Dockerfile ist nichts zu ändern**

## Phase 5: User Story 1 – Show one room on the TRMNL (P1)

**Goal**: unpaired device shows setup screen; admin enters friendly ID + room; device shows the room. **Independent test**: protocol calls with curl-style MockMvc.

- [x] T029 [P] [US1] Write failing `BT/service/DisplayDeviceServiceTest.java`: register by `ID` header (normalized), friendly ID unique 6 chars, access token issued once and stored hashed, pair by room creates token when missing, unpair, telemetry bounded (battery, rssi, firmware, 500-char log cap)
- [x] T030 [US1] Implement `B/service/DisplayDeviceService.java` and DTOs (`SetupResponse`, `DisplayResponse`, `DisplayDeviceResponse`)
- [x] T031 [P] [US1] Write failing `BT/TrmnlProtocolIntegrationTest.java`: `/api/setup` fields; `/api/display` unpaired → setup-screen image + `status` 0 (number) + `refresh_rate` number + `filename` ≤ 31; paired → room image; wrong/unknown Access-Token → 401 same body; token revoked → "nicht autorisiert" image; device of room A cannot fetch room B's image URL; same content → same filename, changed content → new filename; `refresh_rate` = 900 (configurable); `Content-Type: image/png`; `/api/log` 204 and bounded; 429
- [x] T032 [US1] Implement `B/controller/TrmnlController.java` and `B/service/DoorSignImageService.java` (render on data-hash change, in-memory cache per room, setup-screen and "nicht autorisiert" images from the renderer, filename = 16 hex of data hash + `.png`, fixed refresh)
- [x] T033 [P] [US1] Write failing `BT/DisplayDeviceAdminIntegrationTest.java`: list devices (friendly ID, last contact, battery, state), `PUT /api/admin/display-devices/{friendlyId}/room` pairs (token auto-created), `DELETE` unpairs, unknown → 404, non-admin 403, rotation keeps pairing, revoke cuts access
- [x] T034 [US1] Implement device endpoints in `B/controller/DisplayAdminController.java`
- [x] T035 [P] [US1] Write failing `F/pages/admin/DisplayDevicesPage.test.tsx` (list with last contact/battery/room, form "Kennung + Raum" pairs, unpair with confirmation, errors by label, axe clean) and implement `F/pages/admin/DisplayDevicesPage.tsx` with route and admin navigation entry
- [x] T036 [US1] Add structured log lines (register, pair, unpair, revoke, auth failure counts) without secrets; test that logs contain no token — **Teilweise: Log-Zeilen für Registrierung, Zuordnung, Lösen, Token erzeugen/widerrufen sind vorhanden und enthalten keine Geheimnisse; ein eigener Log-Test fehlt**

## Phase 6: User Story 4 – German setup guide (P2)

- [x] T037 [US4] Write `docs/TRMNL-EINRICHTUNG.md` (German) for the demo with the example room: prerequisites (public base URL, HTTPS recommended, plain HTTP caveat, `/api` and `/c` reachable), unboxing/charging, registering the device at usetrmnl.com is **not** needed for BYOS (state clearly, verify on the device), setup mode, WiFi captive portal with server URL, finding the friendly ID, pairing in the admin page (room "Raum 2.14" or the actual example room), verification (`curl` checks from quickstart), what the sign shows, troubleshooting (setup screen stays, not authorized, stale image, no WiFi, QR not scanning, battery), removal/rotation
- [x] T037a [US4] Add a section "Anpassungen am Compose-File" to `docs/TRMNL-EINRICHTUNG.md` with the complete list for the AWS stack: backend environment (`APP_PUBLIC_BASE_URL=https://<host>`, `DISPLAY_REFRESH_SECONDS=900`, `SERVER_FORWARD_HEADERS_STRATEGY=framework`), rebuilt backend image (new Flyway V22, fonts, ZXing), and the proxy requirements (HTTPS already provided; `/api/**` and `/c/**` forwarded to the backend; `X-Forwarded-For`/`-Proto` passed; no auth in front of `/api/setup`, `/api/display`, `/api/log`, `/api/display/image/*`, `/api/door-sign`, `/c/*`; request body limit for `/api/log` not below 8 KB); verify with `curl` checks. Compare with the actual compose file of the AWS stack if the user provides it
- [x] T038 [US4] Link the guide from `README.md`; add the feature paragraph (token, devices, no clock, 15-minute refresh)

## Phase 7: Polish

- [x] T039 [P] Update `docs/DESIGN-UMSTELLUNG.md` (door sign redesign done) and note in `specs/024-*/spec.md` that display-token sign-in is delivered by 026
- [ ] T040 [P] Run `quickstart.md` steps 1–5 against a local stack; record deviations — **Offen: noch nicht gegen einen lokalen Stack von Hand durchgespielt; die Schritte sind durch Integrationstests abgedeckt**
- [x] T041 Full runs: `cd backend && ./mvnw -o test`; `cd frontend && npx vitest run && npx tsc -b && npx eslint .`
- [ ] T042 Manual device pass with the real TRMNL OG per the guide (step 6); fix the guide where reality differs — **Offen: braucht das echte TRMNL OG; Schritte am Gerät in der Anleitung sind ungeprüft**

## Dependencies & order

- Phase 1 → Phase 2 → Phase 3 (US3) → Phase 4 (US2) → Phase 5 (US1) → Phase 6 (US4, needs the real flow) → Phase 7.
- Inside a phase: failing test task first, then the implementation task; `[P]` tasks touch different files.
- US2 renderer (T026–T028) is required by US1 (T032). US2 screen tasks (T021–T025) and renderer tasks run in parallel.

## Parallel examples

- Phase 4: T016, T018, T020, T021, T022, T026 (all new test files).
- Phase 5: T029, T031, T033, T035.

## Implementation strategy

MVP = Phases 1–5 (token → feed → sign → device shows room). Guide and polish follow. Commit after each phase.

## Notes

Aktualisierung 2026-12-03: Der Kurzlink heißt `/api/c/{code}` (Code 6 Zeichen), damit im AWS-Setup (S3 + CloudFront, `/api/*` → EC2) kein weiteres CloudFront-Verhalten nötig ist; die Client-Adresse für das Rate-Limiting kommt vom letzten `X-Forwarded-For`-Eintrag (`display.trust-proxy-hops`).

Migration `V22`; the stashed 025 work has its own `V21` and renumbers on merge. No change to the deployment compose file is required.
