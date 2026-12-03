# Quickstart: Validating the Public Event Title

Prerequisites: Docker Compose stack running (`docker compose up`), an administrator and two normal users (A, B), one room with a seating arrangement.

## Automated

```bash
cd backend && ./mvnw test -Dtest='ReservationEventTitle*,Reservation*,AdminOccupancy*,*Privacy*'
cd frontend && npm test -- --run && npx tsc -b && npx eslint .
```

Expected: all green; the privacy tests now allow exactly "time window and title" for other users.

## Manual walk-through

1. **Create** (user A): open a room, book a slot; leave "Veranstaltung" empty → refused at the field. Enter "Statistik I, Übung" → saved; "Meine Buchungen" shows it. The hint "öffentlich, keine Personennamen" is visible next to the field (spec US1, SC-004).
2. **Others see title only** (user B): open the same room's "Belegungen des Tages" → time window and "Statistik I, Übung"; no booked-for, creator, note, attendees (US2, SC-002).
3. **Door sign**: open `/rooms/<id>/display` during the slot → title shown for the current reservation, and for the next one (US3).
4. **Cancelled slot**: A cancels → B's schedule shows the slot as free, no title; A's history still shows the title (US2.4/2.5).
5. **Old reservation**: insert or keep a reservation without title; open it → no title, no error; editing only the time → refused until a title is entered; cancelling works without a title (FR-001, US4).
6. **Moderation**: a user with the right to manage others' reservations replaces A's title; clearing is refused; B sees the new title.
7. **Validation**: 101 characters → refused naming the limit; title with a line break → refused; `<b>x</b>` is shown literally (FR-007).

Contract details: [contracts/reservations-api-delta.yaml](./contracts/reservations-api-delta.yaml). Data rules: [data-model.md](./data-model.md).
