# Implementation Plan: Public Event Title on Reservations

**Branch**: `022-public-event-title` | **Date**: 2026-12-03 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `specs/022-public-event-title/spec.md`

## Summary

Reservations get a mandatory "event title" (plain text, ≤ 100 characters, trimmed). It is entered in the booking form and the edit form with the visible hint "öffentlich, keine Personennamen", validated on the server for every create/edit path, and shown to everybody who sees the occupancy: the owner and managers (full view), other signed-in users (the redacted view gains exactly one field), the administration occupancy overview, and the door sign (`/rooms/:roomId/display`). Old reservations keep a null title; they can only be edited after a title is entered; status transitions never require one. Moderators with `OTHER_RESERVATION_MANAGE` can replace (not clear) a title through the existing edit flow.

The privacy rule changes in one place: `ReservationResponse.redacted(...)` carries the title, and only for reservations that still occupy the room (not cancelled/expired), so cancelled slots stay anonymous and "free" in the public schedule.

## Technical Context

**Language/Version**: Java 21 / Spring Boot backend; TypeScript / React frontend (as in 024)

**Primary Dependencies**: Existing only — Spring Web MVC, Bean Validation, Spring Data JPA, Flyway; React, zod, Vitest + React Testing Library, axe. No new dependency.

**Storage**: PostgreSQL 17; migration `V21__reservation_event_title.sql` adds nullable `reservation.event_title varchar(100)`; no backfill, no default.

**Testing**: Backend JUnit service + Spring integration tests (privacy matrix, validation, migration of old rows); frontend Vitest/RTL for form, list, day occupancy and door sign; axe check for the hint; `tsc -b`, ESLint.

**Target Platform**: Existing Docker Compose deployment; browser SPA

**Project Type**: Full-stack web application (REST API + React SPA)

**Performance Goals**: None beyond today's; one extra column on already loaded rows.

**Constraints**: Plain text only (React escapes, server rejects control characters); no personal field becomes visible to other users; no title in logs beyond what existing request logging already does (none); title not used in search.

**Scale/Scope**: One column, 2 request records, 1 response record + redaction, 1 admin response entry, 6 frontend components, docs note.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle / Rule | Status | Validation in this Feature Design |
|---|---|---|
| I. Test-First (non-negotiable) | PASS | `tasks.md` orders failing tests before every implementation task; privacy tests that asserted "time window only" are rewritten first (SC-005) |
| II. Typed, consistent code | PASS | Records with Bean Validation on the backend; zod schemas and typed API types on the frontend; no `any` |
| III. Contract-first API | PASS | `contracts/reservations-api-delta.yaml` defines the field, limits and error cases before code; additive change, no version bump needed |
| IV. Secure and data-respecting | PASS | Server-side validation for every path (FR-012); redacted view adds exactly one non-personal field; cancelled/expired stay anonymous; parameterized JPA only |
| V. Simplicity and observability | PASS | One column, no new service, no content filter (moderation reuses `OTHER_RESERVATION_MANAGE`); failures use the existing structured error format |
| Stack constraints | PASS | No new dependency or tool |
| Workflow | PASS | Feature branch from `dev`; tests and CI required for merge |

**Post-design re-check**: PASS. The only structural decision with a trade-off (title in the redacted view only for non-cancelled/non-expired reservations) is recorded in `research.md` D3.

## Project Structure

### Documentation (this feature)

```text
specs/022-public-event-title/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── reservations-api-delta.yaml
├── checklists/
│   └── requirements.md
└── tasks.md             # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/
├── resources/db/migration/V21__reservation_event_title.sql        # new column
└── java/at/mci/igp/raumlotse/
    ├── domain/Reservation.java                                     # eventTitle + accessors
    ├── dto/ReservationCreateRequest.java                           # eventTitle (@NotBlank @Size 100)
    ├── dto/ReservationUpdateRequest.java                           # eventTitle optional on the wire
    ├── dto/ReservationResponse.java                                # eventTitle in full + redacted views
    ├── dto/AdminOccupancyResponse.java                             # BookingEntry.eventTitle
    ├── service/ReservationService.java                             # create/update rules, normalisation
    ├── service/ReservationAccessPolicy.java                        # redaction rule (D3)
    ├── service/AdminOccupancyService.java                          # map title into BookingEntry
    └── repository/OccupancyRepository.java (+ row record)          # select title

backend/src/test/java/at/mci/igp/raumlotse/
    ├── ReservationEventTitleIntegrationTest.java                   # new: validation, privacy matrix, old rows
    ├── service/ReservationServiceEventTitleTest.java               # new: normalisation, edit rules
    └── existing reservation/occupancy/privacy tests                # updated: title in requests; allowed fields

frontend/src/
├── types/reservation.ts                                            # eventTitle on Reservation + payloads
├── components/ReservationForm/{reservationFormSchema.ts,ReservationForm.tsx}   # field + hint
├── components/ReservationList/{reservationMetadataSchema.ts,ReservationList.tsx} # edit field, show title
├── components/RoomDayOccupancy/RoomDayOccupancy.tsx                # title in the day list
├── components/RoomDisplay/RoomDisplay.tsx                          # title for current + next
├── components/ui/fieldLabels.ts                                    # label "Veranstaltung"
└── pages/RoomDetailPage.tsx                                        # wiring only, if needed

docs/DESIGN-UMSTELLUNG.md, specs/013-user-view-admin-mode/spec.md  # A3 note (FR-011)
```

**Structure Decision**: Existing web-application layout (backend + frontend). One migration number is taken: `V21`. Feature 025's work in progress also contains a `V21`; whichever merges second renumbers its migration (noted in research D6).

## Complexity Tracking

No constitution violations; nothing to justify.
