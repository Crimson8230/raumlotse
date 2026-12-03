# Data Model: TRMNL Display Token (026)

## display_token (new)
| Column | Type | Rules |
|---|---|---|
| id | uuid PK | |
| room_id | uuid FK room | at most **one active** (not revoked) token per room (partial unique index `WHERE revoked_at IS NULL`) |
| token_hash | char(64) | SHA-256 hex of the secret; unique; the secret itself is never stored or logged |
| created_at, created_by | timestamptz, uuid | admin who created/rotated |
| revoked_at | timestamptz null | set by revoke and by rotate (old token) |
| last_used_at | timestamptz null | updated at most once a minute |

Rules: created automatically on first pairing or on request (secret shown once for browser use); rotate → old revoked, new created, devices bound to the room keep working; revoke → the room's devices lose access until a token exists again. Room deletion/deactivation revokes tokens.

## display_device (new)
| Column | Type | Rules |
|---|---|---|
| id | uuid PK | |
| device_id | varchar(32) unique | the device's `ID` header (MAC address), normalised upper case |
| friendly_id | varchar(6) unique | shown on the setup screen, e.g. `A1B2C3` |
| access_token_hash | char(64) | SHA-256 of the device's access token issued by `/api/setup` |
| room_id | uuid FK room null | pairing by room; null = unpaired (setup screen); access additionally requires an active display token of that room |
| last_seen_at, battery_voltage, rssi, firmware_version | optional telemetry | from request headers/`/api/log`; bounded lengths, no free text stored beyond 500 chars |
| created_at | timestamptz | |

## room (changed)
`check_in_code varchar(8)` unique, nullable; filled on demand; used by the short link `/c/{code}`.

## Door-sign feed (not stored)
Read model built per request: `house`, `floor`, `room` (id, name), `current` {title, start, end} | null, `next` {title, start} | null, `day` [{start,end,state}] 08:00–20:00, `neighbors` {left,right} each {name, status, eventTitle} | null, `checkInUrl`, `nextChangeAt` (next start/end, used for the adaptive refresh). No clock/date field. No `createdBy`, `reservedFor`, `note`, attendees or device data.

## State
Device: UNREGISTERED → REGISTERED/UNPAIRED (setup screen) → PAIRED (shows room) → UNPAIRED (admin unpairs); token revoked → stays paired but receives a "not authorized" screen.
