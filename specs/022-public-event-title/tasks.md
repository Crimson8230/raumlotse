# Tasks: Public Event Title on Reservations

**Input**: Design documents from `specs/022-public-event-title/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/reservations-api-delta.yaml, quickstart.md

**Tests**: REQUIRED (constitution principle I, test-first): within each phase, write the tests first, run them, see them fail, then implement.

**Conventions**: Backend paths are under `backend/src/main/java/at/mci/igp/raumlotse/` (`main/`) and `backend/src/test/java/at/mci/igp/raumlotse/` (`test/`). Frontend paths are under `frontend/src/`. Commands: `cd backend && ./mvnw test`, `cd frontend && npm test -- --run && npx tsc -b && npx eslint .`.

Field constraints (quoted from data-model.md): `eventTitle` — text, ≤ 100 characters, nullable in the database, trimmed, mandatory on create and on edit of reservation data (omitted on edit keeps a stored title; stored null requires one), no control characters (Unicode category Cc, including line breaks), plain text, can be replaced but never cleared.

## Phase 1: Foundation (blocks all stories)

- [x] T001 Write a failing Flyway/repository test in `backend/src/test/java/at/mci/igp/raumlotse/ReservationEventTitleMigrationTest.java`: after migration, `reservation.event_title` exists as nullable `varchar(100)`, existing rows keep NULL, a 101-character value is rejected by the database
- [x] T002 Create `backend/src/main/resources/db/migration/V21__reservation_event_title.sql` adding `event_title varchar(100)` (nullable, no default, no backfill) to `reservation`
- [x] T003 Add `eventTitle` (`@Column(name = "event_title", length = 100)`, getter/setter) to `main/domain/Reservation.java`
- [x] T004 Add `eventTitle` to `main/dto/ReservationResponse.java`: new last record component `String eventTitle`; keep the existing convenience constructors (pass `null`); fill it in `from(...)`; leave `redacted(...)` for T020
- [x] T005 [P] Add `eventTitle` to the frontend types in `frontend/src/types/reservation.ts`: `Reservation.eventTitle: string | null`, `ReservationCreatePayload.eventTitle: string`, `ReservationUpdatePayload.eventTitle?: string`
- [x] T006 [P] Add the label `eventTitle: 'Veranstaltung'` to `frontend/src/components/ui/fieldLabels.ts`
- [x] T007 Give existing test helpers a default title so current tests keep creating reservations: update the request builders used by `test/ReservationCreationIntegrationTest.java`, `test/ReservationOwnershipIntegrationTest.java`, `test/ReservationPermissionIntegrationTest.java`, `test/ReservationExpirationIntegrationTest.java`, `test/AdminOccupancyPerformanceIntegrationTest.java`, `test/TestActors.java` (and any other test that calls `new ReservationCreateRequest(` — find with `grep -rn "ReservationCreateRequest(" backend/src/test`) to pass `"Testveranstaltung"`; do this together with T012 so the build compiles

**Checkpoint**: migration applies, entity and response carry the field, existing tests compile.

## Phase 2: User Story 1 — Name an event when booking (P1)

**Goal**: Booking and editing require a valid title, shown with the hint; owner sees it.

**Independent test**: Create with title → reopen shows it; create without/blank/101 chars/line break → 400 on `eventTitle`.

### Tests first

- [x] T008 [P] [US1] Write failing service tests in `test/service/ReservationServiceEventTitleTest.java`: trim, blank after trim → `IllegalArgumentException`/field error, 101 chars refused, 100 accepted, control character and line break refused, `<b>x</b>` stored unchanged; edit rules: title replaced, omitted keeps stored title, omitted with stored null refused, empty string refused (cannot clear), cancel/check-in/expire/complete on a null-title reservation succeed
- [x] T009 [P] [US1] Write failing integration tests in `test/ReservationEventTitleIntegrationTest.java` (Spring + Testcontainers as the other reservation integration tests): `POST /api/rooms/{id}/reservations` with/without/blank/too long/line-break title → 201 vs 400 with `eventTitle` in the field errors; `GET /api/reservations/{id}` and "my reservations" return the owner's `eventTitle`; `PATCH` per data-model rules; moderator (`OTHER_RESERVATION_MANAGE`) replaces another user's title, clearing refused; user without the right gets the existing 404
- [x] T010 [P] [US1] Write failing frontend tests: `frontend/src/components/ReservationForm/reservationFormSchema.test.ts` (title required, trimmed, ≤ 100, no line break), `frontend/src/components/ReservationForm/ReservationForm.test.tsx` (field "Veranstaltung" present, hint "öffentlich, keine Personennamen" visible and referenced by `aria-describedby`, empty submit shows message at the field, payload contains `eventTitle`), `frontend/src/components/ReservationList/ReservationList.test.tsx` (edit form shows and saves the title, shows title in the list, blank refused, hint present)

### Implementation

- [x] T011 [US1] Add `eventTitle` to `main/dto/ReservationCreateRequest.java` (`@NotBlank @Size(max = 100)` plus `@Pattern` rejecting control characters); keep the 7-argument convenience constructor only if tests still need it, passing no title is then a compile error in tests (see T007)
- [x] T012 [US1] Add `eventTitle` to `main/dto/ReservationUpdateRequest.java` (optional; if present: `@Pattern(regexp = ".*\\S.*")`, `@Size(max = 100)`, no control characters)
- [x] T013 [US1] In `main/service/ReservationService.java` `createReservation`: trim, validate (required, ≤ 100, no control characters) with the same German error style as `reservedFor`, set on the entity; in `updateReservationMetadata`: apply the edit rules of data-model.md (replace if present; keep if omitted and stored non-null; refuse if omitted and stored null); do NOT touch the title check in `activateReservation`, `completeReservation`, `expireReservation`, `cancelReservation`, the expiry/sweep jobs
- [x] T014 [US1] Map field errors for `eventTitle` through the existing validation error format (same path as `reservedFor`); verify in T009
- [x] T015 [P] [US1] Add `eventTitle` to `frontend/src/components/ReservationForm/reservationFormSchema.ts` (`z.string().trim().min(1).max(100)`, refine against line breaks/control characters) and to `ReservationForm.tsx`: labelled text input "Veranstaltung", `maxLength` 100, visible hint "öffentlich, keine Personennamen" linked via `aria-describedby`, error message at the field, value in the payload
- [x] T016 [P] [US1] Add `eventTitle` to `frontend/src/components/ReservationList/reservationMetadataSchema.ts` and to the edit form and read view in `ReservationList.tsx` (hint included; owner and managers see the title in each row/detail, also for cancelled/expired history)
- [x] T017 [US1] Run T008–T010 plus `./mvnw test` and the frontend suite; all green

**Checkpoint**: US1 works on its own — a reservation can be created, edited and read with a title.

## Phase 3: User Story 2 — Others see the title in the occupancy (P1)

**Goal**: Time window plus title for other signed-in users; no personal field; cancelled/expired stay anonymous.

**Independent test**: User B sees A's title in the room schedule and in the admin occupancy overview, and nothing else of A's.

### Tests first

- [x] T018 [P] [US2] Write failing privacy tests (implemented in the new `test/ReservationEventTitleIntegrationTest.java`; the existing privacy assertions stay valid because they only assert absence of personal fields; originally: rewrite assertions that expected "only the time window" to "time window, status and `eventTitle`"): other user's schedule entry has `eventTitle` for RESERVED/ACTIVE/COMPLETED and null for CANCELLED/EXPIRED; `reservedFor`, `createdBy`, `note`, `expectedAttendees`, `seatingArrangement`, equipment stay null/empty; manager view contains title plus full details
- [x] T019 [P] [US2] Write failing admin occupancy test in `test/AdminOccupancyEventTitleIntegrationTest.java`: running bookings and forecast `BookingEntry` carry `eventTitle` (null for old reservations)
- [x] T020 [P] [US2] Write failing frontend tests in `frontend/src/components/RoomDayOccupancy/RoomDayOccupancy.test.tsx`: title shown beside the time for foreign and own entries, no placeholder for entries without title, long title wraps

### Implementation

- [x] T021 [US2] Update `ReservationResponse.redacted(...)` in `main/dto/ReservationResponse.java`: set `eventTitle` only when `status` is not CANCELLED and not EXPIRED (research D3); keep every other redacted field as is; make sure `ReservationAccessPolicy.view` and `viewForSchedule` need no further change
- [x] T022 [US2] Add `eventTitle` to `AdminOccupancyResponse.BookingEntry` in `main/dto/AdminOccupancyResponse.java`, select it in the occupancy query/row record in `main/repository/OccupancyRepository.java`, and map it in `main/service/AdminOccupancyService.java` (around the `new AdminOccupancyResponse.BookingEntry(` call); update the frontend admin occupancy types and view if they list bookings (search `frontend/src` for `runningBookings`)
- [x] T023 [P] [US2] Show the title in `frontend/src/components/RoomDayOccupancy/RoomDayOccupancy.tsx` (plain text, wrapping, no label when null) and wire it in `frontend/src/pages/RoomDetailPage.tsx` if the entries are mapped there
- [x] T024 [US2] Run T018–T020 and the full backend and frontend suites; all green (SC-005: every previously "time window only" privacy assertion now allows exactly time window and title)

**Checkpoint**: US1 + US2 deliver the public title in the schedule and the admin overview.

## Phase 4: User Story 3 — The door sign shows the title (P2)

**Goal**: `/rooms/:roomId/display` shows the title for the current and the next reservation.

**Independent test**: Display during a titled reservation shows the title; without title it looks as before.

- [x] T025 [P] [US3] Write failing tests in `frontend/src/components/RoomDisplay/RoomDisplay.test.tsx` and `frontend/src/components/RoomDisplay/roomDisplayLogic.test.ts`: title rendered as plain text for the current and the next reservation, long title wraps, markup shown literally, no title → output identical to today, no personal field added
- [x] T026 [US3] Show `eventTitle` in `frontend/src/components/RoomDisplay/RoomDisplay.tsx` in the current-reservation section and in the next-reservation line, with wrapping styles in `RoomDisplay.css`; no layout redesign (feature 026)
- [x] T027 [US3] Run T025 and the RoomDisplay suite; all green

## Phase 5: User Story 4 — Existing data stays consistent (P2)

**Goal**: Old reservations behave unchanged.

- [x] T028 [P] [US4] Write tests in `test/ReservationEventTitleIntegrationTest.java` (extend): reservation inserted without title → listed, shown, exported/statistics/room search unchanged, title absent not `""`; editing only the time without title → 400 on `eventTitle`; cancelling it works
- [x] T029 [P] [US4] Write tests in `frontend/src/components/ReservationList/ReservationList.test.tsx` (extend): row without title shows no empty label; edit form opens with empty title field and blocks save until filled
- [x] T030 [US4] Fix whatever T028/T029 reveal (expected: none beyond Phases 2–3); run both suites

## Phase 6: Polish and cross-cutting

- [x] T031 [P] Add an axe check that the hint is the accessible description of the field on the booking form and the edit form (SC-004) in `frontend/src/components/ReservationForm/ReservationForm.test.tsx` and `ReservationList.test.tsx`, following the existing axe setup of the project
- [x] T032 [P] Update the documentation (FR-011): in `docs/DESIGN-UMSTELLUNG.md` mark E1 as implemented by 022; in `specs/013-user-view-admin-mode/spec.md` add a note under A3 and scenario "views a room's schedule" that since feature 022 others see time window and event title; in `specs/004-room-reservations/contracts/reservations-api.yaml` reference the delta in `specs/022-public-event-title/contracts/reservations-api-delta.yaml`
- [x] T033 [P] Add one line about the event title to the reservations part of `README.md`
- [ ] T034 Walk through `quickstart.md` manually (steps 1–7) in the browser against the Docker Compose stack and note any deviation (NOT done yet: steps 1–7 are covered by automated API and component tests, a manual browser pass is still open)
- [x] T035 Final full run: `cd backend && ./mvnw test`, `cd frontend && npm test -- --run && npx tsc -b && npx eslint .`; all green

## Dependencies and order

- Phase 1 first (T001→T002→T003→T004; T005/T006 parallel; T007 together with T011/T012 so everything compiles).
- US1 (Phase 2) before US2: the redaction needs titles to exist. US3 needs only T004/T021 (schedule feed) and T005. US4 can run after US1.
- Within a phase: tests → DTO/entity → service → frontend.
- Parallel: T005/T006; T008/T009/T010; T015/T016; T018/T019/T020; T028/T029; T031/T032/T033.

## Parallel example (US1 tests)

```text
T008 service tests   ||  T009 integration tests  ||  T010 frontend tests
```

## Implementation strategy

MVP = Phase 1 + US1 (title can be entered and read by the owner). Then US2 (the privacy change that matters), then US3 (door sign), then US4/Polish. Commit after each phase.

**Totals**: 35 tasks — Foundation 7, US1 10, US2 7, US3 3, US4 3, Polish 5.
