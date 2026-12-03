# Feature Specification: Public Event Title on Reservations

**Feature Branch**: `022-public-event-title`

**Created**: 2026-10-14

**Status**: Draft

**Input**: User description: "Veranstaltungstitel öffentlich (E1): Reservierungen erhalten ein Feld „Veranstaltungstitel“. Fremde sehen künftig zusätzlich zum Zeitfenster den Titel (hebt Annahme A3 aus Feature 013 auf). Das Buchungsformular erhält ein Feld „Veranstaltung“ mit dem Hinweis „öffentlich, keine Personennamen“. Es braucht eine Redaktionsregel, damit keine Personennamen im öffentlich sichtbaren Titel landen." (Decision E1 of 2026-10-14, `docs/DESIGN-UMSTELLUNG.md` sections 4 and 6.)

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Name an event when booking (Priority: P1)

A person who books a room must enter the title of the event (for example "Statistik I, Übung") in a dedicated field "Veranstaltung" of the booking form. The form states next to the field that the title is public and must not contain personal names. The title is saved with the reservation and shown to the owner in their own booking lists and details.

**Why this priority**: Without a stored title there is nothing to show to anyone else; this is the smallest slice that delivers a usable field.

**Independent Test**: Create a reservation with a title, reopen it, and see the same title; try to create one without a title and see that it is refused with a message at the field.

**Acceptance Scenarios**:

1. **Given** the booking form for a free time slot, **When** the user enters "Statistik I, Übung" in "Veranstaltung" and submits, **Then** the reservation is saved with that title and the owner sees it in "Meine Buchungen" and in the reservation details.
2. **Given** the booking form, **When** the user looks at the "Veranstaltung" field, **Then** the hint "öffentlich, keine Personennamen" is visible next to the field and is available to assistive technology as the field's description.
3. **Given** the booking form, **When** the user leaves "Veranstaltung" empty, **Then** the booking is refused with a message at the field and nothing is saved.
4. **Given** a title consisting only of spaces, **When** the user submits, **Then** it is treated as empty and refused like scenario 3.
5. **Given** a title longer than the maximum length, **When** the user submits, **Then** the booking is refused with a message at the field naming the limit.
6. **Given** an existing reservation of the owner, **When** the owner edits it, **Then** the title can be changed like other editable fields but not removed; an existing reservation without a title (created before this feature) can be saved only after a title is entered, also when the user changes only other data such as the time. Status transitions that do not edit the reservation's data (cancelling, check-in, expiry) never require a title.
7. **Given** a reservation of another user whose title contains a personal name, **When** a user with the right to manage other users' reservations clears or changes the title, **Then** the change is saved and other users see the new title. A title cannot be cleared, only replaced.
8. **Given** a user without that right, **When** the user tries to change the title of another user's reservation, **Then** the change is refused like any other edit of a foreign reservation.

---

### User Story 2 - Other users see the title in the occupancy (Priority: P1)

Wherever other users already see that a time slot is occupied (room detail "Belegungen des Tages", room schedule, administration occupancy overview), they now also see the event title of that reservation. They still see no personal details: not the booked-for person, not the creator, not the note, not attendees.

**Why this priority**: This is the point of the decision E1 and the part that changes the privacy rule from feature 013 (assumption A3).

**Independent Test**: As user B, open the schedule of a room that user A booked with a title and see time window plus title but none of A's personal details.

**Acceptance Scenarios**:

1. **Given** user A has a reservation with title "Statistik I, Übung", **When** signed-in user B views the room's schedule for that day, **Then** B sees the time window and the title, and no booked-for person, creator, note or participant count.
2. **Given** a reservation created before this feature and therefore without a title, **When** another user views the schedule, **Then** only the time window is shown, as before, without an empty placeholder or label.
3. **Given** a user with the right to manage other users' reservations, **When** the user views the same reservation, **Then** the title is shown together with the details that the user already sees.
4. **Given** a cancelled, expired or completed reservation, **When** the owner views their booking history or a user with the right to manage other users' reservations views the administration lists, **Then** the title is shown there like for active reservations.
5. **Given** a cancelled or expired reservation, **When** other users view the public day schedule, **Then** the slot is shown as free as today and no title appears (the schedule shows occupancy only).

---

### User Story 3 - The door sign shows the title (Priority: P2)

The door sign display of a room (`/rooms/:roomId/display`, feature 005) shows the title of the current reservation, and the next one where it already shows the next reservation, in addition to what it shows today. The visual redesign of the sign is not part of this feature.

**Why this priority**: The title's purpose is that people at the door can tell which event takes place; this is the second place where occupancy is public.

**Independent Test**: Book a room with a title, open the display during the slot, and see the title next to the time window.

**Acceptance Scenarios**:

1. **Given** a room with an active reservation titled "Statistik I, Übung", **When** the display is open, **Then** it shows the title in addition to its current content, as plain text, and no personal details.
2. **Given** the next reservation is shown on the display, **When** it has a title, **Then** the title is shown with it.
3. **Given** a reservation without a title (created before this feature), **When** the display shows it, **Then** it looks exactly as before.
4. **Given** a very long title, **When** the display shows it, **Then** it wraps within the sign and does not cut off or overflow.

---

### User Story 4 - Existing data stays consistent (Priority: P2)

Reservations that exist before the feature have no title and keep working unchanged everywhere. Views that deliberately show only the occupancy (time window) keep doing so apart from the title.

**Why this priority**: Protects current users and the documented privacy rule from regressions.

**Independent Test**: Run the existing reservation and occupancy tests unchanged plus the new ones; open an old reservation and see no title and no error.

**Acceptance Scenarios**:

1. **Given** reservations created before the feature, **When** any list or detail view loads them, **Then** they show no title and no error.
2. **Given** an older reservation without a title, **When** it is exported, listed in statistics or used in room search, **Then** behaviour is unchanged.

---

### Edge Cases

- Title contains only whitespace, or leading/trailing whitespace: trimmed; empty after trimming means no title.
- Booking flows that create a reservation without the booking form (for example by administrators): they also need a title, validated the same way on the server.
- Title with markup or control characters: shown as plain text only, never interpreted.
- Title contains an e-mail address, phone number or a person's name despite the hint: a moderator can change or clear it (FR-006); no automatic detection.
- Two users book the same room at different times with identical titles: no uniqueness rule.
- Concurrent edit of the title and another field of the same reservation: handled by the existing update rules of reservations.
- User with a very narrow screen or large text size: the title wraps and does not truncate silently (existing room detail rules).

## Clarifications

### Session 2026-10-14

- Q: Is the title also mandatory when editing a reservation created before this feature? → A: Yes, any edit of reservation data requires a title; status transitions do not.
- Q: Is the owner informed when a moderator replaces the title? → A: No, no notification mechanism.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: A reservation MUST carry an event title of at most 100 characters, stored as plain text. The title is mandatory when a reservation is created or its data is edited, including edits of reservations that predate this feature; reservations that exist before this feature may have no title as long as their data is not edited. Status transitions (cancelling, check-in, expiry) do not require a title.
- **FR-002**: The booking form and the reservation edit form MUST offer a field labelled "Veranstaltung" with the visible hint "öffentlich, keine Personennamen", exposed as the field's accessible description.
- **FR-003**: The title MUST be trimmed; a title that is empty after trimming MUST be refused on creation and when editing, with a message at the field.
- **FR-004**: The owner and users with the right to manage other users' reservations MUST see the title in all views that show reservation details.
- **FR-005**: Every signed-in user who can see that a time slot of a room is occupied MUST additionally see the title of that reservation, and MUST NOT thereby gain access to the booked-for person, creator, note, participant count, equipment or seating of other users' reservations.
- **FR-006**: The public title MUST be subject to an editorial rule so that personal names do not end up in it. The rule is enforced by the visible hint (FR-002) and by moderation: users with the right to manage other users' reservations MUST be able to change (replace) the title of any reservation, using the existing edit flow, but not clear it; no automatic content check is performed.
- **FR-007**: Titles MUST be displayed as plain text; markup in a title MUST NOT be interpreted.
- **FR-008**: Reservations created before this feature MUST remain valid and display without a title; no placeholder title is invented for them.
- **FR-009**: The door sign display (`/rooms/:roomId/display`) MUST show the title of the reservations it already shows (current and next), as plain text. The title MUST NOT be used in room search in this feature.
- **FR-010**: The title of cancelled, expired and completed reservations MUST be shown wherever those reservations are shown (owner's history, administration lists); the public day schedule keeps showing only current occupancy, so such slots appear free and without title.
- **FR-012**: The server MUST validate presence and length of the title for every way a reservation is created or edited, not only for the booking form.
- **FR-011**: The documented privacy rule of feature 013 (assumption A3) MUST be updated in the design documentation to state that others see time window and title.

### Key Entities

- **Reservation**: gains the attribute "event title" (mandatory for new and edited reservations, short plain text; public to signed-in users in the schedule and on the room's door sign). Existing attributes and their visibility rules are unchanged.
- **Occupancy view of a reservation**: the reduced view seen by other users; changes from "time window" to "time window and event title".

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A user can add the event title while booking with one extra field; 100% of newly created reservations have a title.
- **SC-002**: In 100% of checked views for other users (room detail, room schedule, administration occupancy), the title appears together with the time window and no personal field of the reservation appears.
- **SC-003**: 100% of reservations that existed before the release open without error and show no title; the door sign shows them as before.
- **SC-004**: The hint "öffentlich, keine Personennamen" is present on every form that edits the title, verified by an automated check and the axe suite.
- **SC-005**: All existing reservation, occupancy and privacy tests continue to pass; each privacy test that asserted "no detail but the time window" is replaced by an equivalent assertion that allows only time window and title.

## Assumptions

- The owner is not notified when a moderator replaces the title (decision 2026-10-14); the changed title simply appears in their lists.
- The title is mandatory for new reservations and edits (decision 2026-10-14); older reservations stay without title. There is no default title and no suggested wording for bookings that are not an event (no "Eigenarbeit" hint); users type what fits.
- "Public" means visible to every signed-in user in the schedule, and on the door sign display of the room. Anonymous visitors see the title only on the door sign. Search, floor display and the visual redesign of the door sign are separate, later features.
- The existing free-text "note" stays private and unchanged; the title is a separate, short field.
- A length limit of 100 characters is enough for course titles and fits one line of the room schedule on wrapping.
- The booked-for person remains a different field and is never part of the public view.
- Restricting booking to lecturers (E2), German equipment names (E3), the student view, search by event, floor display and the redesign of the door sign are out of scope.
- Reservations are edited through the existing update rules and permissions; moderation reuses the existing right to manage other users' reservations, so no new permission is introduced.
