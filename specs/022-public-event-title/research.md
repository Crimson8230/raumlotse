# Research: Public Event Title on Reservations

## D1 — Where does the title live?

- **Decision**: New nullable column `reservation.event_title varchar(100)`; `Reservation.eventTitle` on the entity.
- **Rationale**: The field is a property of one reservation, short, and has its own visibility rule. A separate table would only add joins.
- **Alternatives**: Reuse `note` (rejected: private, 2000 chars, different rule); NOT NULL with a placeholder default (rejected by the spec: no invented titles for old rows).

## D2 — Mandatory, but old rows stay null

- **Decision**: Mandatory is enforced in the service on create and on edit of reservation data; the column stays nullable. On edit, an omitted `eventTitle` keeps an existing title; if the stored title is null, the request must supply one. Status transitions (cancel, check-in, expire, complete) do not call the title check.
- **Rationale**: Matches FR-001 and the clarification of 2026-10-14. Bean Validation alone cannot express "required only if the stored value is null", so the rule sits in `ReservationService.updateReservationMetadata`.
- **Alternatives**: `@NotBlank` on the update request (rejected: would force every PATCH to resend the title); DB NOT NULL (rejected: old rows).

## D3 — Redaction rule

- **Decision**: `ReservationResponse.redacted(...)` gains `eventTitle`. It is filled only for reservations that still occupy the room (status not CANCELLED and not EXPIRED); for those two it stays null.
- **Rationale**: `GET /api/rooms/{id}/reservations` returns reservations of every status and the frontend hides cancelled/expired ones. Putting titles of cancelled foreign reservations on the wire would expose more than the spec allows (US2 scenario 5) even if the UI hides it.
- **Alternatives**: Title for all statuses (rejected, see above); filter cancelled/expired out of the endpoint (rejected: changes an existing contract the owner's views rely on).

## D4 — Normalisation and plain text

- **Decision**: Trim; collapse nothing else; empty after trim → 400 with field error `eventTitle`; length > 100 → 400 naming the limit; control characters (Unicode category Cc, including newlines) → 400. Shown via React text nodes only; no `dangerouslySetInnerHTML`.
- **Rationale**: One line per title keeps the schedule and the door sign predictable; plain text per FR-007.
- **Alternatives**: Silent stripping of control characters (rejected: user would not see what was saved).

## D5 — Moderation

- **Decision**: No new permission. Replacing a title of another user's reservation uses the existing edit flow guarded by `OTHER_RESERVATION_MANAGE`; clearing is refused by the same rule as for owners. No notification (clarification).
- **Rationale**: Spec FR-006 and clarification; `ReservationAccessPolicy.canManage` already encodes the right.

## D6 — Migration number

- **Decision**: `V21__reservation_event_title.sql`.
- **Rationale**: `dev` ends at V20. The unmerged branch `025-map-editor-ux-overhaul` (work in progress, stashed) also uses V21 (`V21__floor_map_file_metadata.sql`); Flyway forbids duplicates, so the later merge renumbers (to V22). This is a merge-time chore, not a design problem.

## D7 — Admin occupancy overview

- **Decision**: Add `eventTitle` to `AdminOccupancyResponse.BookingEntry` for running bookings and forecast entries; the response doc comment "no personal data" stays true because titles are public by decision E1.
- **Rationale**: Spec US2 names the administration occupancy overview explicitly.

## D8 — Existing tests

- **Decision**: Tests that create reservations through the API or the service receive a default title through the shared test helpers; privacy tests that assert "only time window" are rewritten to "only time window and title" (SC-005).
- **Rationale**: Constitution I and SC-005.

## D9 — Door sign

- **Decision**: `RoomDisplay` shows the title for the current and the next reservation as plain wrapped text; no layout redesign (reserved for feature 026).
- **Rationale**: Spec US3; the feed it reads (`/api/rooms/{id}/reservations`) already uses the redacted view, so no extra endpoint is needed here.

## Open items

None blocking. Note for feature 026: the design board shows an event *type* ("ÜBUNG") in addition to the title; this feature delivers the title only.
