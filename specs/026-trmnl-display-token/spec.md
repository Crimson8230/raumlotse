# Feature Specification: TRMNL Display Token and Redesigned Door Sign

**Feature Branch**: `026-trmnl-display-token`

**Created**: 2026-12-03

**Status**: Draft

**Input**: User description: "Feature 026 – TRMNL display token and redesigned door sign. Show the door sign of exactly one room on a TRMNL OG e-ink display (800×480, 2 or 4 grays, image max 90,000 bytes) in a demo, selected by a per-room token. Prerequisite: Feature 022 (public event title) is implemented and merged first. Includes: per-room display tokens (create, show once, rotate, revoke), a read-only display feed without personal names, the door sign redesigned per the design canvas 'Raumlotse Designsystem' (board Türschild 800×480) with neighbor strips and the check-in QR code right-aligned next to the room name, TRMNL integration as a self-hosted server (bring your own server) with a server-rendered image of the door sign, and a German setup guide for the demo. Out of scope: floor display, stairs/elevator on the door sign, TRMNL cloud plugins, other TRMNL models, multi-device playlists."

## Clarifications

### Session 2026-12-03

- Q: Which TRMNL model is used? → A: TRMNL OG (800×480, 2 or 4 grays); the device is new and not yet registered or started.
- Q: Where does the server run? → A: On a host in the internet that the TRMNL can reach; transport security and token secrecy therefore matter.
- Q: Do the neighbor strips of the design stay? → A: Yes, display-only, without any actions. A stray note on the design board about check-in/cancel actions in the strips was an error and is void.
- Q: Does the check-in QR code stay on the door sign? → A: Yes, right-aligned next to the room name.
- Q: How does the device learn which room it shows? → A: The TRMNL setup portal only takes a server address, so a token cannot be typed into the device. The device registers itself with its device ID and shows a setup screen with a short friendly ID; an administrator pairs that friendly ID with a room's active display token.
- Q: Pair a device with the token or with the room? → A: With the **room**. The administrator enters the device's friendly ID and picks the room; the system creates the room's display token automatically if none is active. Administrators never handle a token for a TRMNL.
- Q: Show clock and date? → A: No. A clock, a "now" marker or a "Stand" time would change the picture at every refresh and cost power. The sign shows no current time; it is recalculated at each refresh, and the refresh is timed to the next change of the room's state.
- Q: What comes first? → A: Feature 022 (public event title) is implemented and merged before this feature; this feature uses its event title. Feature 022 has no event *type* (the design board's "ÜBUNG" label); the type is not part of this feature, the "JETZT" block shows the title only (a type field can be added later).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Show one room's door sign on the TRMNL via a token (Priority: P1)

As an administrator preparing a demo, I want to create a token for one room and connect the TRMNL display to it, so that the display shows the current door sign of exactly that room and keeps it up to date without anybody signing in.

**Why this priority**: This is the demo goal. Without a token-bound, self-updating display on the device nothing can be shown.

**Independent Test**: Create a token for a room, pair the TRMNL with it, and verify that the device shows that room's door sign and that, after a reservation changes, the next refresh shows the change.

**Acceptance Scenarios**:

1. **Given** an administrator, **When** they create a display token for a room, **Then** the token is shown exactly once in full and afterwards only a masked hint and creation time are visible.
2. **Given** a TRMNL that has been set up with the server address and shows its setup screen with a friendly ID, **When** an administrator enters that friendly ID for the room (the room's token is created automatically if needed), **Then** at its next refresh the device shows the door sign of that room at 800×480.
3. **Given** a paired display, **When** a reservation of that room starts, ends or changes, **Then** the display shows the changed state at its next refresh and does not need to show any clock.
4. **Given** a paired display, **When** the token is revoked, **Then** the display no longer receives the room's data, and the device shows a clear "not authorized" notice at its next refresh instead of stale data.
5. **Given** a token for room A, **When** it is used to request data for room B (by any means), **Then** the request is denied and nothing about room B is revealed.

---

### User Story 2 - Read the redesigned door sign at a glance (Priority: P1)

As a visitor in front of a room, I want to see the room, what is happening now, what comes next and how busy the day is, so that I can decide in seconds whether the room is free or where to go.

**Why this priority**: The redesigned layout is the content of the demo and must also be readable on the e-ink display with only 2 or 4 gray levels.

**Independent Test**: Open the door sign of a room with a current event, a next event and neighbors; compare to the design board; render it at 800×480 in 2 and 4 grays and verify that everything remains readable and the QR code scannable.

**Acceptance Scenarios**:

1. **Given** a room with a current event, **When** the sign is shown, **Then** it shows the house and floor, the room name large, a block "JETZT" with event title and time range, a line "Danach" with the next event and its time range, a day strip from 08:00 to 20:00 with busy periods and free periods (no "now" marker), and no clock, date or "Stand" time.
2. **Given** a room without a current event, **When** the sign is shown, **Then** the "JETZT" block states that the room is free (and until when, if a next event exists) instead of showing an empty block.
3. **Given** a room without further events today, **When** the sign is shown, **Then** the "Danach" line states that nothing further is planned today.
4. **Given** neighbor rooms to the left and/or right (Feature 024), **When** the sign is shown, **Then** a narrow strip on the respective side shows direction arrow, room name, free/busy status and the neighbor's current or next event title; the strips are display-only with no actions; a side without a neighbor shows no strip.
5. **Given** the check-in feature is available for the room, **When** the sign is shown, **Then** the check-in QR code is placed right-aligned next to the room name, large enough to be scanned from a normal reading distance, and the sign states what the code is for.
6. **Given** the sign is rendered in only 2 or 4 gray levels, **When** a person reads it, **Then** busy vs. free and every text remain distinguishable without relying on color.
7. **Given** any reservation, **When** the sign is shown, **Then** it shows only event titles and times; it never shows who booked or reserved, notes, device icons, administrator controls or a back link.
8. **Given** the in-app page of a room's door sign, **When** it is opened by a signed-in user, **Then** it shows the same new layout.

---

### User Story 3 - Manage display tokens (Priority: P2)

As an administrator, I want to see, rotate and revoke the tokens of rooms, so that I can replace a lost token or take a display out of service.

**Why this priority**: Required for safe operation of a publicly reachable display, but the demo can start with creation alone.

**Independent Test**: Create, rotate and revoke a token and verify that the old token stops working immediately after rotation or revocation.

**Acceptance Scenarios**:

1. **Given** a room with a token, **When** an administrator rotates it, **Then** a new token is shown once and the old token stops working immediately.
2. **Given** a room with a token, **When** an administrator revokes it, **Then** it stops working immediately and the room shows "no active display token".
3. **Given** a non-administrator, **When** they try to create, rotate, revoke or list tokens, **Then** access is denied.
4. **Given** a token, **When** an administrator views the token list, **Then** they see room, creation time, last use and state (active/revoked), but never the token itself.

---

### User Story 4 - Set up the TRMNL for the demo with a guide (Priority: P2)

As the person running the demo, I want a German step-by-step guide using our example room, so that I can bring a brand-new TRMNL OG into service without prior knowledge of the device.

**Why this priority**: The device is new and unregistered; without the guide the demo depends on trial and error.

**Independent Test**: Hand the guide to a person who has never set up a TRMNL and verify that they reach a displayed door sign of the example room without outside help.

**Acceptance Scenarios**:

1. **Given** the guide, **When** followed from unboxing, **Then** it covers charging/starting the device, entering setup mode, connecting it to the WiFi, entering the server address in the setup portal, creating the room token, pairing, and verifying the result.
2. **Given** typical problems (device cannot reach the server, wrong or revoked token, image too large, display not updating), **When** the person consults the troubleshooting part, **Then** each problem lists symptom, likely cause and fix.
3. **Given** the guide, **When** read, **Then** it uses the actual example room, address pattern and names of this project and contains no real secrets.

---

### Edge Cases

- The token is unknown, malformed, revoked or belongs to a deleted/deactivated room: the request is denied with the same generic answer for all of these cases, and the device shows a clear notice.
- Many wrong tokens in a short time from one source: requests are rate limited without affecting valid displays.
- The room has no events today, only one event, or events spanning midnight: the day strip and the "JETZT"/"Danach" texts remain correct and nothing overflows.
- A very long event title: it is shortened visibly (ellipsis) or wrapped without overlapping other elements.
- A very long room name: it shrinks stepwise, then wraps, then ends with an ellipsis (FR-015b) and never overlaps or moves the QR code.
- Neighbor data is unavailable (no network/scale, or Feature 024 reports no neighbors): the strips are omitted and the rest of the sign is unchanged.
- The check-in link is unavailable: no QR code is shown and the room name uses the full width.
- The device asks for the image more often than the room changes: it must not re-download an unchanged image.
- The server is unreachable by the device: the device keeps showing its last image; staleness is visible to administrators through the device list (last contact), not on the sign.
- The device clock/time zone differs from the server: the displayed times always follow the server's configured time zone; the sign shows no current time.
- The generated image would exceed the device's size limit: a reduced variant is delivered instead of failing.

## Requirements *(mandatory)*

### Functional Requirements

**Display token**

- **FR-001**: Administrators MUST be able to create a display token for a room; the full token MUST be shown exactly once at creation.
- **FR-002**: The system MUST store tokens only in a form from which the original cannot be recovered, and MUST NOT write tokens to logs.
- **FR-003**: A token MUST grant read-only access to the door-sign data of exactly one room and to nothing else.
- **FR-004**: Administrators MUST be able to rotate and revoke a room's token; the previous token MUST stop working immediately.
- **FR-005**: Each room MUST have at most one active token at a time.
- **FR-006**: Unknown, malformed, revoked and expired tokens MUST be denied with an indistinguishable answer, and repeated failures MUST be rate limited.
- **FR-007**: The system MUST record when each token was last used and show it to administrators, never the token itself.
- **FR-008**: Only administrators MAY manage tokens; this feature provides the "one-time-code sign-in for displays" that Feature 024 deferred.

**Display data**

- **FR-009**: For a valid token the system MUST provide the door-sign data of that room in one consistent read-only form: house and floor, room name, current event (title, time range), next event (title, time range), the day's occupancy for the day strip, neighbors (direction, name, free/busy status, current or next event title), check-in link, time of last update and time of next refresh.
- **FR-010**: Display data MUST contain no personal names and no notes; only event titles and times, as defined by Feature 022.
- **FR-011**: The display data MUST NOT reveal anything about rooms other than the token's room and its neighbors' name, direction, status and event title.
- **FR-012**: The day strip MUST cover 08:00–20:00 of the current day and mark busy periods, free periods and the current time.

**Door sign layout**

- **FR-013**: The door sign MUST follow the design board "Türschild · E-Paper 800×480" of the canvas "Raumlotse Designsystem": header with house/floor, large room name, block "JETZT", line "Danach", day strip (no "now" marker), and the two neighbor strips; it shows no clock, date or "Stand" text, so the image only changes when content changes.
- **FR-014**: The neighbor strips MUST be display-only and contain no actions such as check-in or cancel.
- **FR-015**: The check-in QR code MUST be right-aligned next to the room name, MUST remain scannable when rendered in 2 or 4 gray levels, and MUST be omitted without leaving a gap when no check-in link exists. The title row is made taller than in the design board so the code fits beside the name without shrinking the "JETZT" block below its minimum.
- **FR-015a**: The QR code on the sign MUST encode a short check-in link of at most 45 characters that leads to the same check-in as today's link, so that the code has at most 29 modules per side (today's link has 41 and is too dense for this display). It MUST be drawn with whole pixels per module (at least 4 px) on a white tile with a quiet zone of at least 2 modules, which gives a side length of about 132 px. Existing printed or tagged links MUST keep working.
- **FR-015b**: The room name MUST adapt to long names: it is shown at full size up to a first length limit, then shrinks gradually in steps down to a minimum size, then wraps onto a second line, and from a final limit on is cut off with an ellipsis ("…"). The QR code keeps its size and position in all of these cases.
- **FR-016**: The sign MUST be fully readable in 2 and 4 gray levels, using patterns, borders and lightness instead of color to separate states.
- **FR-017**: The sign MUST NOT show person names, notes, device icons, administrator controls or navigation links.
- **FR-018**: The in-app route of a room's door sign MUST use the same layout; signed-in views MAY additionally keep their existing navigation outside the sign.
- **FR-019**: Long titles and names MUST be shortened or wrapped without overlapping other elements.

**TRMNL integration**

- **FR-020**: The system MUST act as a self-hosted server for the TRMNL OG, answering the device's three protocol calls (setup, display and log) as defined by the TRMNL firmware, with the response fields and types the firmware expects.
- **FR-021**: The display response MUST point to an image of the current door sign of the device's room and MUST carry a file name that changes only when the image content changes and is at most 31 characters long, and the refresh interval as a number of seconds. The interval is timed to the next change of the room's displayed state (next start or end of an event), within configurable bounds (default 2 to 30 minutes).
- **FR-022**: The image MUST be exactly 800×480, in 2 or 4 gray levels, no larger than 90,000 bytes, and MUST show the same content and the same structure as the on-screen door sign (same data, same order, same truncation rules); fonts, proportions and the QR code follow the design board.
- **FR-023**: The device's access credential MUST be bound to exactly one room through that room's display token; a device MUST NOT be able to obtain another room's image. When the token is revoked the device stops receiving the room's data; rotating the token does not unpair devices, because they are bound to the room.
- **FR-023a**: A device that contacts the server for the first time MUST be registered with a short friendly ID and receive its own access credential; until it is paired it MUST show a setup screen that states the friendly ID and says that an administrator has to pair it. Administrators MUST be able to list registered devices (friendly ID, last contact, battery, state), pair a device with a room by its friendly ID (creating the room's token if none is active), and unpair it.
- **FR-024**: The refresh interval MUST be configurable; the bounds apply to the adaptive interval of FR-021.
- **FR-025**: When the token is invalid or revoked, the device MUST receive an image or message that clearly says so, never a stale door sign.
- **FR-026**: The system MUST provide a health indication and structured log lines for display requests (device identifier, room, outcome) without logging tokens or personal data.

**Operations and security**

- **FR-027**: The service MUST be reachable over an encrypted connection when exposed to the internet, and token handling MUST rely on that; the guide MUST state this requirement.
- **FR-028**: Display endpoints MUST be rate limited per source and per token.
- **FR-029**: Rendering MUST run as a separate service of the project's deployment setup, so the demo can be started with the project's usual start command.

**Setup guide**

- **FR-030**: The project MUST include a German setup guide for the demo covering unboxing and registering the TRMNL OG, entering setup mode, entering the server address in the setup portal, creating the room token, pairing, verification and troubleshooting, using the example room of this project.

### Key Entities *(include if feature involves data)*

- **Display token**: Credential bound to exactly one room; has state (active/revoked), creation time, last use; the original value is only known at creation.
- **Display device**: A TRMNL, identified by its device identifier and a short friendly ID; registered on first contact, then paired with one room via that room's active token; has last contact time, last delivered image and device status as reported.
- **Door-sign data**: Read-only snapshot for one room: house/floor, name, current event, next event, day occupancy, neighbors, check-in link, update and refresh times.
- **Door-sign image**: The rendered 800×480 gray-level picture of a room's door-sign data at a point in time, identified by a content-dependent name.
- **Event (from Feature 022)**: A reservation's public event title that the sign shows instead of any person.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A person with the guide and a new TRMNL OG brings the display of the example room into service in 30 minutes or less.
- **SC-002**: After a reservation of the displayed room changes, the display shows the change at its next refresh; after a change, the next refresh is at most the upper bound of the interval away (default 30 minutes), and a state change by time (event start/end) appears within 1 minute after it.
- **SC-003**: In 100% of tests, a token for room A yields no data of any other room and a revoked or rotated token yields no data at all within 5 seconds of the change.
- **SC-004**: 100% of delivered images are 800×480 and at most 90,000 bytes for rooms with up to 12 events per day and the longest allowed titles.
- **SC-005**: The check-in QR code on the rendered 2- and 4-gray image is read successfully by common phone cameras from 1 m distance in at least 9 of 10 attempts, and still fits beside the room name for the longest allowed room name.
- **SC-006**: In a reading test with at least 5 people, each names the current event, the next event and whether a neighbor room is free within 10 seconds, using the 4-gray rendering.
- **SC-007**: No display data, log line or image contains a person's name, a note or a token value.
- **SC-008**: Requests for the same room within the same refresh interval return the same image name (no repeated rendering or download); the name changes only when the displayed content changes (the sign contains no clock).

## Assumptions

- Feature 022 (public event title) is implemented before work on this feature begins (it is on branch `022-public-event-title` and this branch is based on it); the sign relies on its event title and its rule that titles contain no personal names. An event type is not part of 022 and not shown on the sign.
- Feature 023 (path network) and Feature 024 (neighbors) are available; the sign uses their neighbor data and omits the strips where none exist.
- The TRMNL OG is used; other TRMNL models, the cloud plugin mechanisms of TRMNL and multi-device playlists are out of scope.
- The server runs on a host reachable from the internet, with an encrypted connection provided by the existing deployment in front of the application (the demo stack runs on AWS with its own compose file; this feature adds no proxy and requires no change to that deployment beyond configuring the public base URL). Without encryption the device still works, but secrets travel in clear text; the guide says so.
- The device is new and not yet registered; the setup guide assumes no prior TRMNL knowledge. Whether the new device's firmware allows entering a custom server address in the setup portal has to be confirmed on the real device during the demo preparation; if not, the guide documents the required firmware step.
- The floor display (Etagenanzeige), stairs and elevator entries, buildings other than the room's own, and any actions on the sign (check-in, cancel) are out of scope.
- The current check-in link (room id in the address, 91 characters, 41 QR modules) stays valid; a shorter link is added for the sign only. Measured with the project's QR library: a link of up to 40 characters gives 29 modules, today's link 41 (43 with margin, about 160 px at 3.7 px per module).
- One active display token per room is sufficient for the demo; several simultaneous displays per room are not needed.
- Times follow the server's configured time zone; a day runs from 00:00 to 24:00 and the day strip shows 08:00–20:00.
- The existing design system "Papier & Tinte" (colors, type, patterns) applies; colors are only an enhancement on screens and are replaced by patterns and lightness on the e-ink rendering.
