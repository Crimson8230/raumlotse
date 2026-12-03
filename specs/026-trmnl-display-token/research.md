# Research: TRMNL Display Token and Redesigned Door Sign (026)

## D1 – Integration mode: BYOS, server-rendered image
- **Decision**: The backend acts as a self-hosted TRMNL server (`/api/setup`, `/api/display`, `/api/log`) and serves a PNG per room.
- **Rationale**: The TRMNL cloud webhook (12 requests/hour) and polling plugins need the cloud to reach our data; the screens API has no image upload. BYOS needs only the device to reach our server, which is given (server on the internet).
- **Alternatives**: Cloud private plugin (rejected: out of scope, rate-limited, data leaves the system).

## D2 – Rendering: Java2D in the backend (revised 2026-12-03)
- **Decision**: The backend draws the sign itself with Java2D (`BufferedImage` 800×480, TYPE_BYTE_GRAY, embedded fonts from resources, hatching/borders, QR via ZXing core) and writes a 4-level PNG (2 bits); if it exceeds 90,000 bytes it falls back to 2 levels. Both the e-ink image and the React sign consume the same feed (`DoorSignService`), and both follow one written layout spec (`contracts/door-sign-layout.md`: sizes, positions, truncation order).
- **Rationale**: The stack runs on the AWS free tier (about 1 GB RAM) with the user's own compose file that should not change. Chromium would need a new container and several hundred MB; Java2D needs neither a compose change nor extra memory.
- **Trade-off**: The layout exists twice (React on screen, Java for e-ink). Drift is limited by the shared feed, the layout spec and golden-image tests that check positions and text decisions.
- **Alternatives**: Headless Chromium sidecar (rejected: compose change, memory); Chromium inside the backend image (rejected: memory, image size).
- **To verify**: The backend runtime image must have the native libraries for Java2D text (freetype/fontconfig). If missing, one `apt-get install` line in `backend/dockerfile` (our file, built into the image) is enough; checked by an integration test that renders in the Docker image.

## D3 – Token vs. device credential
- **Decision**: Two secrets with different jobs. The **display token** (per room, shown once, only SHA-256 stored, 32 random bytes URL-safe) authorises the read-only feed of exactly one room. The **device access token** (issued by `/api/setup`, only hash stored) identifies one device; the device is *paired* to the room's active display token and loses access when that token is revoked or rotated.
- **Rationale**: The TRMNL portal only accepts a server URL, so a token cannot be typed into the device (spec clarification). Hashes with a high-entropy random secret need no slow KDF.
- **Alternatives**: Token in the server URL (rejected: ends in logs and the device cannot change per-room URL); one shared secret (rejected: no per-room isolation).

## D4 – Public paths and CSRF
- **Decision**: `/api/setup`, `/api/display`, `/api/log`, the image endpoint and the door-sign feed are `permitAll` in Spring Security, excluded from CSRF and from `RoleAccessFilter` (like `/api/health`), and authenticate by their own header token inside a dedicated service. Administration of tokens/devices stays under `/api/admin/**` with the ADMIN rule.
- **Rationale**: Devices have no session or CSRF token. The role filter is deny-by-default, so each public path is listed explicitly and covered by `AuthorizationMatrixTest`.

## D5 – Browser display by token (no TRMNL)
- **Decision**: `/display/sign#token=<displayToken>`; the page reads the fragment and calls the feed with an `Authorization: Bearer` header. Serves a kiosk browser or a test; the TRMNL path does not need it.
- **Rationale**: A fragment is never sent to a server and never appears in access logs.
- **Existing route**: `/rooms/:roomId/display` keeps session auth and uses the same React component and the same feed shape (via the existing session endpoint adapted to the new data).

## D6 – Short check-in link for the QR code
- **Decision**: New column `room.check_in_code varchar(8)` (6 random characters in practice, unique, created on demand). `GET /api/c/{code}` redirects (302) to `/rooms/{id}/check-in`, which still requires sign-in. QR content: `https://<host>/api/c/<code>` (≈ 50 chars with a CloudFront host → 29 modules at error correction L).
- **Rationale**: Today's link with a UUID needs 41 modules (≈ 3.7 px/module) – below the 4 px requirement. No personal data in the code.
- **Alternatives**: Shorter room UUID encoding (rejected: not stable under redirect rules).

## D7 – Time zone, refresh and image name
- **Decision**: Everything on the sign uses `Europe/Berlin` (as statistics and mail). The sign shows no clock or date (decision 2026-12-03). The image `filename` is the first 16 hex chars of the SHA-256 of the *sign data* + `.png` (≤ 31 chars), so it changes only when content changes (SC-008). `refresh_rate` is fixed: `display.refresh-seconds` (default 900 = 15 min), decision 2026-12-03 for simplicity and battery.
- **Rationale**: OG battery life; an identical name tells the firmware not to re-download; a state change by time shows up at the next 15-minute refresh at the latest.

## D8 – Neighbor strips
- **Decision**: Reuse `RoutingService.neighbors` (feature 024) and `RoomStatusService.statusOf` for status; add the current/next public event title of each neighbor via the same reservation query as the room itself.
- **Rationale**: No new neighbor logic; titles are already public (022). Strips are display-only.

## D9 – Rate limiting
- **Decision**: In-memory token bucket keyed by device ID or IP (e.g. 30 requests/minute for setup/display/log, 10/minute for failed token attempts), no new dependency; HTTP 429 with `Retry-After`. Revoked/unknown tokens return the same 401 without hints which room exists.
- **Alternatives**: Bucket4j (rejected: new dependency for one use); proxy-level limits only (kept as additional hardening in the guide).

## D10 – Transport security and serving (revised)
- **Decision**: No proxy, no Caddy, no compose change in this feature. The public base URL comes from the property `app.public-base-url` (used for `image_url` and the QR link). Encryption is whatever the existing AWS deployment provides; the guide states that plain HTTP works with the device but exposes secrets and recommends HTTPS (existing proxy, load balancer or CDN).
- **Rationale**: The user runs the stack on AWS with their own compose file and wants to avoid commissioning changes. The frontend is already published there.
- **To confirm with the operator**: that `/api/**` reaches the backend from the internet. Revised 2026-12-03: the short link lives under `/api/c/…` precisely so that no further route (CloudFront behavior) is needed; the existing AWS setup is S3 (frontend) + CloudFront (`/api` to the EC2 backend).

## D11 – Migration number
- **Decision**: `V22__display_tokens_and_devices.sql` (V21 is taken by feature 022; the stashed 025 work has its own V21 and must renumber on merge – chore, not design).

## D12 – Image size and gray levels
- **Decision**: 4 gray levels (2-bit palette PNG); if > 90,000 bytes, retry with 2 levels. Layout uses hatching/borders/lightness only. A render test asserts 800×480, ≤ 90,000 bytes, `image/png`.

## D13 – Pairing by room (decision 2026-12-03)
- **Decision**: The admin enters the device's friendly ID and picks a room (`PUT /api/admin/display-devices/{friendlyId}/room`); the room's display token is created automatically when none is active. `display_device.room_id` binds the device to the room; revoking the room's token cuts all its devices, rotating does not.
- **Rationale**: Less to handle for the admin, nothing secret to copy for the TRMNL.

## Open items
Verify on the real device: firmware behaviour with the image `Content-Type` and the setup-screen flow.
