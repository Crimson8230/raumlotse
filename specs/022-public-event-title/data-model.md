# Data Model: Public Event Title on Reservations

## Reservation (changed)

| Attribute | Type | Rules |
|---|---|---|
| `eventTitle` (column `event_title`) | text, ≤ 100 chars, **nullable** | Trimmed; mandatory on create and on edit of reservation data (see below); null only for reservations created before this feature; no control characters; plain text |

All other attributes and their visibility are unchanged.

### Rules

1. **Create**: `eventTitle` required; empty after trim → 400 (field `eventTitle`); > 100 → 400.
2. **Edit** (`PATCH /api/reservations/{id}`):
   - request carries a title → validated like create, replaces the stored title (also by moderators);
   - request carries no title and the stored title is non-null → stored title is kept;
   - request carries no title and the stored title is null → 400 (field `eventTitle`).
   A title can be replaced, never cleared.
3. **Status transitions** (activate/check-in, complete, expire, cancel): no title check.
4. **Migration**: existing rows keep `event_title = NULL`.

## Views of a reservation

| View | Who | `eventTitle` |
|---|---|---|
| Full (`from`) | owner; user with `OTHER_RESERVATION_MANAGE` | always, if set |
| Schedule / redacted | other signed-in users, door sign | set only while the reservation occupies the room (status ≠ CANCELLED, ≠ EXPIRED); otherwise null |
| Admin occupancy `BookingEntry` | users allowed to see the overview | if set |

No other field becomes visible in the redacted view (booked-for, creator, note, attendees, equipment, seating stay null/empty).

## State

Title has no states of its own; it follows the reservation. Status transitions leave it unchanged.
