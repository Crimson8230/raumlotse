# Feature Specification: Public Event Title on Reservations

**Feature Branch**: `021-public-event-title`

**Created**: 2026-10-14

**Status**: Draft

**Input**: User description: "Veranstaltungstitel öffentlich (E1): Reservierungen erhalten ein Feld „Veranstaltungstitel“. Fremde sehen künftig zusätzlich zum Zeitfenster den Titel (hebt Annahme A3 aus Feature 013 auf). Das Buchungsformular erhält ein Feld „Veranstaltung“ mit dem Hinweis „öffentlich, keine Personennamen“. Es braucht eine Redaktionsregel, damit keine Personennamen im öffentlich sichtbaren Titel landen." (Decision E1 of 2026-10-14, `docs/DESIGN-UMSTELLUNG.md` sections 4 and 6.)

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Name an event when booking (Priority: P1)

A person who books a room can enter the title of the event (for example "Statistik I, Übung") in a dedicated field "Veranstaltung" of the booking form. The form states next to the field that the title is public and must not contain personal names. The title is saved with the reservation and shown to the owner in their own booking lists and details.

**Why this priority**: Without a stored title there is nothing to show to anyone else; this is the smallest slice that delivers a usable field.

**Independent Test**: Create a reservation with a title, reopen it, and see the same title; create one without a title and see that booking still works.

**Acceptance Scenarios**:

1. **Given** the booking form for a free time slot, **When** the user enters "Statistik I, Übung" in "Veranstaltung" and submits, **Then** the reservation is saved with that title and the owner sees it in "Meine Buchungen" and in the reservation details.
2. **Given** the booking form, **When** the user looks at the "Veranstaltung" field, **Then** the hint "öffentlich, keine Personennamen" is visible next to the field and is available to assistive technology as the field's description.
3. **Given** the booking form, **When** the user leaves "Veranstaltung" empty, **Then** the booking is accepted without a title.
4. **Given** a title consisting only of spaces, **When** the user submits, **Then** it is treated as empty.
5. **Given** a title longer than the maximum length, **When** the user submits, **Then** the booking is refused with a message at the field naming the limit.
6. **Given** an existing reservation of the owner, **When** the owner edits it, **Then** the title can be added, changed or removed like other editable fields.
7. **Given** a reservation of another user whose title contains a personal name, **When** a user with the right to manage other users' reservations clears or changes the title, **Then** the change is saved and other users see the new title (or none).
8. **Given** a user without that right, **When** the user tries to change the title of another user's reservation, **Then** the change is refused like any other edit of a foreign reservation.

---

### User Story 2 - Other users see the title in the occupancy (Priority: P1)

Wherever other users already see that a time slot is occupied (room detail "Belegungen des Tages", room schedule, administration occupancy overview), they now also see the event title of that reservation. They still see no personal details: not the booked-for person, not the creator, not the note, not attendees.

**Why this priority**: This is the point of the decision E1 and the part that changes the privacy rule from feature 013 (assumption A3).

**Independent Test**: As user B, open the schedule of a room that user A booked with a title and see time window plus title but none of A's personal details.

**Acceptance Scenarios**:

1. **Given** user A has a reservation with title "Statistik I, Übung", **When** signed-in user B views the room's schedule for that day, **Then** B sees the time window and the title, and no booked-for person, creator, note or participant count.
2. **Given** a reservation without a title, **When** another user views the schedule, **Then** only the time window is shown, as before, without an empty placeholder or label.
3. **Given** a user with the right to manage other users' reservations, **When** the user views the same reservation, **Then** the title is shown together with the details that the user already sees.
4. **Given** a cancelled, expired or completed reservation, **When** other users view the schedule, **Then** no title of it is shown (only active and upcoming occupancy is public, as today).

---

### User Story 3 - Existing data and exports stay consistent (Priority: P2)

Reservations that exist before the feature have no title and keep working unchanged everywhere. Responses and views that deliberately show only the occupancy (time window) keep doing so apart from the title.

**Why this priority**: Protects current users and the documented privacy rule from regressions.

**Independent Test**: Run the existing reservation and occupancy tests unchanged plus the new ones; open an old reservation and see no title and no error.

**Acceptance Scenarios**:

1. **Given** reservations created before the feature, **When** any list or detail view loads them, **Then** they show no title and no error.
2. **Given** the room status shown on the device display, **When** the feature is deployed, **Then** the display shows exactly what it showed before (title on the display is a separate feature).

---

### Edge Cases

- Title contains only whitespace, or leading/trailing whitespace: trimmed; empty after trimming means no title.
- Title with markup or control characters: shown as plain text only, never interpreted.
- Title contains an e-mail address, phone number or a person's name despite the hint: a moderator can change or clear it (FR-006); no automatic detection.
- Two users book the same room at different times with identical titles: no uniqueness rule.
- Concurrent edit of the title and another field of the same reservation: handled by the existing update rules of reservations.
- User with a very narrow screen or large text size: the title wraps and does not truncate silently (existing room detail rules).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A reservation MUST be able to carry an optional event title of at most 100 characters, stored as plain text.
- **FR-002**: The booking form and the reservation edit form MUST offer a field labelled "Veranstaltung" with the visible hint "öffentlich, keine Personennamen", exposed as the field's accessible description.
- **FR-003**: The title MUST be trimmed; a title that is empty after trimming MUST be stored as "no title".
- **FR-004**: The owner and users with the right to manage other users' reservations MUST see the title in all views that show reservation details.
- **FR-005**: Every signed-in user who can see that a time slot of a room is occupied MUST additionally see the title of that reservation, and MUST NOT thereby gain access to the booked-for person, creator, note, participant count, equipment or seating of other users' reservations.
- **FR-006**: The public title MUST be subject to an editorial rule so that personal names do not end up in it. The rule is enforced by the visible hint (FR-002) and by moderation: users with the right to manage other users' reservations MUST be able to change or clear the title of any reservation, using the existing edit flow; no automatic content check is performed.
- **FR-007**: Titles MUST be displayed as plain text; markup in a title MUST NOT be interpreted.
- **FR-008**: Reservations created before this feature MUST remain valid and display without a title.
- **FR-009**: The title MUST NOT be shown on the room device display and MUST NOT be used in room search in this feature.
- **FR-010**: Only the title of reservations that count as occupancy (reserved, active) MUST be visible to other users; cancelled, expired or completed reservations MUST NOT expose their title to other users.
- **FR-011**: The documented privacy rule of feature 013 (assumption A3) MUST be updated in the design documentation to state that others see time window and title.

### Key Entities

- **Reservation**: gains the attribute "event title" (optional, short plain text, public to signed-in users while the slot counts as occupancy). Existing attributes and their visibility rules are unchanged.
- **Occupancy view of a reservation**: the reduced view seen by other users; changes from "time window" to "time window and event title".

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A user can add an event title while booking without any additional step beyond typing it; booking time does not increase for users who leave it empty.
- **SC-002**: In 100% of checked views for other users (room detail, room schedule, administration occupancy), the title appears together with the time window and no personal field of the reservation appears.
- **SC-003**: 100% of reservations that existed before the release open without error and show no title.
- **SC-004**: The hint "öffentlich, keine Personennamen" is present on every form that edits the title, verified by an automated check and the axe suite.
- **SC-005**: All existing reservation, occupancy and privacy tests continue to pass; each privacy test that asserted "no detail but the time window" is replaced by an equivalent assertion that allows only time window and title.

## Assumptions

- The title is optional; making it mandatory would block existing flows and the check-in/display flows that have no title. (Decision can be revisited with the student view feature.)
- "Public" means visible to every signed-in user, as occupancy is today. Showing it to anonymous visitors or on the door display is a separate feature (door sign, floor display).
- The existing free-text "note" stays private and unchanged; the title is a separate, short field.
- A length limit of 100 characters is enough for course titles and fits one line of the room schedule on wrapping.
- The booked-for person remains a different field and is never part of the public view.
- Restricting booking to lecturers (E2), German equipment names (E3), the student view and search by event are out of scope.
- Reservations are edited through the existing update rules and permissions; moderation reuses the existing right to manage other users' reservations, so no new permission is introduced.
