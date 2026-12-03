# Research: TRMNL Display Token and Redesigned Door Sign (026)

## D1 – Integration mode: BYOS, server-rendered image
- **Decision**: The backend acts as a self-hosted TRMNL server (`/api/setup`, `/api/display`, `/api/log`) and serves a PNG per room.
- **Rationale**: The TRMNL cloud webhook (12 requests/hour) and polling plugins need the cloud to reach our data; the screens API has no image upload. BYOS needs only the device to reach our server, which is given (server on the internet).
- **Alternatives**: Cloud private plugin (rejected: out of scope, rate-limited, data leaves the system).

## D2 – Rendering: headless browser sidecar
- **Decision**: A small Node service (Playwright/Chromium + `sharp`) in docker-compose opens the real frontend door-sign page at 800×480 and returns a grayscale PNG (4 levels, optimized, ≤ 90,000 bytes; falls back to 2 levels if too large). The backend asks it, caches the result and serves it.
- **Rationale**: One layout implementation (React) for screen and e-ink (spec FR-016: same sign); fonts and hatching are rendered exactly as in the browser. A Java renderer would duplicate the layout.
- **Alternatives**: Java2D/Batik drawing (rejected: second layout, font work); render on the device side (not possible).

## D3 – Token vs. device credential
- **Decision**: Two secrets with different jobs. The **display token** (per room, shown once, only SHA-256 stored, 32 random bytes URL-safe) authorises the read-only feed of exactly one room. The **device access token** (issued by `/api/setup`, only hash stored) identifies one device; the device is *paired* to the room's active display token and loses access when that token is revoked or rotated.
- **Rationale**: The TRMNL portal only accepts a server URL, so a token cannot be typed into the device (spec clarification). Hashes with a high-entropy random secret need no slow KDF.
- **Alternatives**: Token in the server URL (rejected: ends in logs and the device cannot change per-room URL); one shared secret (rejected: no per-room isolation).

## D4 – Public paths and CSRF
- **Decision**: `/api/setup`, `/api/display`, `/api/log`, the image endpoint and the door-sign feed are `permitAll` in Spring Security, excluded from CSRF and from `RoleAccessFilter` (like `/api/health`), and authenticate by their own header token inside a dedicated service. Administration of tokens/devices stays under `/api/admin/**` with the ADMIN rule.
- **Rationale**: Devices have no session or CSRF token. The role filter is deny-by-default, so each public path is listed explicitly and covered by `AuthorizationMatrixTest`.

## D5 – Which URL does the renderer open?
- **Decision**: `/display/sign#token=<displayToken>`; the page reads the fragment and calls the feed with an `Authorization: Bearer` header. A short-lived, renderer-only token is not needed because the renderer runs inside the compose network.
- **Rationale**: A fragment is never sent to a server and never appears in access logs.
- **Existing route**: `/rooms/:roomId/display` keeps session auth and uses the same React component and the same feed shape (via the existing session endpoint adapted to the new data).

## D6 – Short check-in link for the QR code
- **Decision**: New column `room.check_in_code varchar(8)` (random, unique, created on demand). `GET /c/{code}` redirects (302) to `/rooms/{id}/check-in`, which still requires sign-in. QR content: `https://<host>/c/<code>` (≈ 38–42 chars → 29 modules).
- **Rationale**: Today's link with a UUID needs 41 modules (≈ 3.7 px/module) – below the 4 px requirement. No personal data in the code.
- **Alternatives**: Shorter room UUID encoding (rejected: not stable under redirect rules).

## D7 – Time zone, refresh and image name
- **Decision**: Everything on the sign uses `Europe/Berlin` (as statistics and mail). Refresh rate 300 s by default (property `display.refresh-seconds`). The image `filename` is the first 16 hex chars of the SHA-256 of the *sign data* (including the rounded time) + `.png` (≤ 31 chars). The clock is rounded to the refresh interval, so the name changes once per interval and not within it (SC-008 as amended).
- **Rationale**: OG battery life; an identical name tells the firmware not to re-download.

## D8 – Neighbor strips
- **Decision**: Reuse `RoutingService.neighbors` (feature 024) and `RoomStatusService.statusOf` for status; add the current/next public event title of each neighbor via the same reservation query as the room itself.
- **Rationale**: No new neighbor logic; titles are already public (022). Strips are display-only.

## D9 – Rate limiting
- **Decision**: In-memory token bucket keyed by device ID or IP (e.g. 30 requests/minute for setup/display/log, 10/minute for failed token attempts), no new dependency; HTTP 429 with `Retry-After`. Revoked/unknown tokens return the same 401 without hints which room exists.
- **Alternatives**: Bucket4j (rejected: new dependency for one use); proxy-level limits only (kept as additional hardening in the guide).

## D10 – Transport security and serving the frontend
- **Decision**: Add a `caddy` service to docker-compose (profile `public`) that terminates HTTPS (automatic certificates for a domain, or plain HTTP for a LAN demo), serves the built frontend, and proxies `/api` and `/c` to the backend. The sidecar reaches the frontend and backend directly in the compose network.
- **Rationale**: Today the frontend only runs under Vite; the renderer and the public demo need a served build. The TRMNL firmware supports HTTPS; plain HTTP stays possible for a lab demo and is documented as less safe.

## D11 – Migration number
- **Decision**: `V22__display_tokens_and_devices.sql` (V21 is taken by feature 022; the stashed 025 work has its own V21 and must renumber on merge – chore, not design).

## D12 – Image size and gray levels
- **Decision**: The sidecar quantizes to 4 gray levels (palette PNG, 2 bits) and reports its size; if > 90,000 bytes it retries with 2 levels. The design uses hatching/borders/lightness only, so both modes stay readable. A render test asserts ≤ 90,000 bytes, 800×480 and `image/png`.

## Open items
None blocking. Verify on the real device in the demo: firmware version behaviour with the `Content-Type` of the image and the setup-screen flow (documented in the guide).
