# Quickstart: Validating 026

Prerequisites: the existing stack (db, backend) – no additional service, an administrator, one room "Raum 2.14" with neighbors and a reservation with title today; TRMNL OG not yet needed for steps 1–5.

## Automated
```bash
cd backend && ./mvnw test -Dtest='Display*,DoorSign*,Trmnl*,AuthorizationMatrix*'
cd frontend && npx vitest run && npx tsc -b && npx eslint .
```

## Manual
1. **Token**: admin creates a token for the room → shown once; reload shows only status; rotate → old token gives 401; revoke → 401.
2. **Feed**: `curl -H "Authorization: Bearer <token>" https://<host>/api/door-sign` → only that room; no `createdBy/reservedFor/note`.
3. **Sign**: open `https://<host>/display/sign#token=<token>` at 800×480 → layout per spec, QR scannable, long title shrinks/wraps/ellipsis.
4. **Image**: `curl` the image URL → 800×480 PNG (drawn by the backend, no clock/date), ≤ 90,000 bytes; grayscale preview readable.
5. **Protocol** (pairing: admin enters the friendly ID for the room; token is created automatically): `curl -H "ID: AA:BB:CC:DD:EE:FF" https://<host>/api/setup` → friendly ID; `/api/display` unpaired → setup screen; pair in admin → next `/api/display` returns room image, `status` 0, numeric `refresh_rate`, `filename` ≤ 31 chars and stable inside the interval.
6. **Device**: follow `docs/TRMNL-EINRICHTUNG.md` with the real TRMNL OG.
