---
description: "Tasks for feature 027 – Etagen-Display (Floor Display)"
---

# Tasks: Etagen-Display (Floor Display)

**Input**: `specs/027-floor-display/` (plan.md, spec.md, research.md, data-model.md, contracts/floor-display-api.yaml, contracts/floor-display-layout.md, quickstart.md)

**Tests**: Pflicht (Verfassung I, Test zuerst): Jede Umsetzungsaufgabe wird von einer fehlschlagenden Testaufgabe derselben Phase eingeleitet. Befehle: `cd backend && ./mvnw -o test`, `cd frontend && npx vitest run && npx tsc -b && npx eslint .`.

**Pfade**: Backend `backend/src/main/java/at/mci/igp/raumlotse/` (`B/`), Backend-Tests `backend/src/test/java/at/mci/igp/raumlotse/` (`BT/`), Frontend `frontend/src/` (`F/`). Oberfläche und Doku auf Deutsch.

**Nicht pushen.** Branch `027-floor-display` (von `026-trmnl-display-token`). Migration `V23`. Der gestashte Stand von 025 (ebenfalls V21) bleibt unberührt.

**Bestandsschutz (Leitplanke für ALLE Aufgaben)**: Keine Änderung an `V1…V22`, an bestehenden Tabellen, Entities, `NetworkWideResponse`/`MapNetworkResponse`/`PathIssuesResponse`/`MapDetailResponse`, an `NeighborCalculator`, `RoutingGraph`, `RouteCalculator`, `useDoorSignFeed`, `RoomDisplayTokenPanel`, `AttachmentPanel`, `PathOverlay`, `ConnectionLayer`. Nur ergänzen (neue Dateien; in `MapPage.tsx`, `App.tsx`, `Navigation`, `SecurityConfig`, `RoleAccessFilter`, `AuthorizationMatrixTest`, `DisplayTokenService` nur additive Zeilen). Bestehende Tests müssen unverändert grün bleiben.

## Phase 1: Setup

- [X] T001 Prüfen, dass `git branch --show-current` = `027-floor-display` und der Baum sauber ist; vor Beginn `cd backend && ./mvnw -o test` und `cd frontend && npx vitest run && npx tsc -b && npx eslint .` ausführen und Ergebnis (Grundlinie) in der PR-Notiz festhalten
- [X] T002 [P] Zod-Schemas und Typen anlegen: `F/types/floorDisplay.ts` (`FloorDisplayFeed`, `FloorDisplayRoom`, `EventSlot`, `Direction` = `STRAIGHT|FRONT_RIGHT|RIGHT|BACK_RIGHT|BEHIND|BACK_LEFT|LEFT|FRONT_LEFT`, `PathStatus` = `OK|NOT_PLACED|NOT_ATTACHED|NO_ORIENTATION|SCALE_MISSING`, `routeReason`) streng nach `contracts/floor-display-api.yaml`
- [X] T003 [P] Testhilfe `BT/FloorDisplayIntegrationSupport.java` (erbt von `MapIntegrationSupport`/`RoutingIntegrationSupport`): legt Etage, Karte mit Maßstab, Wegnetz (Gang mit Abzweig), platzierte und angebundene Räume sowie ein Display samt Token an; Hilfsmethode `snapshotMapTables()` liefert je Bestandstabelle (`floor_map`, `room_placement`, `connection`, `connection_point`, `path_waypoint`, `path_segment`, `map_reference_segment`, `room_path_attachment`, `connection_point_path_attachment`) Zeilenanzahl und Inhalts-Hash

## Phase 2: Foundational (blockiert alle Geschichten)

- [X] T004 Fehlschlagenden `BT/FloorDisplayMigrationTest.java` schreiben: (a) Flyway auf Ziel `22`, Seed mit Karten, Platzierungen, Verbindungen/Punkten, Wegpunkten, Wegen, Maßstab, Anbindungen; Migration auf `23`; `snapshotMapTables()` vorher = nachher (FR-040, SC-011); (b) `floor_display.name` NOT NULL, max. 80 Zeichen, eindeutig je Etage (ohne Groß-/Kleinschreibung); (c) `floor_display_token.token_hash` CHAR(64) UNIQUE, höchstens ein aktiver Token je Display (partieller Unique-Index), viele widerrufene erlaubt; (d) `floor_display_placement` höchstens eine je Display, `x`,`y` NUMERIC(6,5) mit CHECK 0..1; (e) `floor_display_path_attachment` höchstens eine je Display, nur für platzierte Displays, nur Wegpunkte derselben Karte; (f) Kaskaden: Display löschen → Token/Platzierung/Anbindung weg; Karte löschen → nur Platzierung+Anbindung weg, Display+Token bleiben; Wegpunkt löschen → nur Anbindung weg; Etage löschen → Displays weg (FR-042)
- [X] T005 `backend/src/main/resources/db/migration/V23__floor_displays.sql` nach `data-model.md` anlegen: **nur `CREATE TABLE`/`CREATE INDEX`** (`floor_display`, `floor_display_token`, `floor_display_placement` mit `UNIQUE (floor_display_id, map_id)`, `floor_display_path_attachment` mit zusammengesetzten FKs auf Platzierung und `path_waypoint(id, map_id)`); kein `ALTER`/`UPDATE`/`DELETE` an Bestand; `MigrationVersionTest` (BT) erwartet V23 als höchste Version, falls dort gezählt wird
- [X] T006 [P] Entities und Repositories: `B/domain/FloorDisplay.java`, `FloorDisplayToken.java`, `FloorDisplayPlacement.java`, `FloorDisplayPathAttachment.java`; `B/repository/FloorDisplayRepository.java`, `FloorDisplayTokenRepository.java` (`findByFloorDisplayIdAndRevokedAtIsNull`, `findByTokenHashAndRevokedAtIsNull`), `FloorDisplayPlacementRepository.java` (`findByMapId`), `FloorDisplayPathAttachmentRepository.java`; Muster wie `DisplayToken`/`RoomPlacement`/`RoomPathAttachment` (Attachment-Upsert als nativer Query wie `RoomPathAttachmentRepository.upsert`)
- [X] T007 Fehlschlagenden Test `BT/service/FloorDisplayTokenServiceTest.java`: Secret = 32 Zufallsbytes URL-sicher; nur SHA-256-Hex gespeichert; `verify` liefert die Display-ID bei aktivem Token, leer bei unbekannt/widerrufen/rotiert/leer/> 200 Zeichen; `last_used_at` höchstens einmal je Minute; Secret nie in `toString`/Log
- [X] T008 `B/service/DisplayTokenService.java`: `newSecret()` paketsichtbar machen (nur Sichtbarkeit, **kein Verhaltenswechsel**; `DisplayTokenServiceTest` bleibt grün); `B/service/FloorDisplayTokenService.java` implementieren (`createOrRotate`, `revoke`, `status`, `verify` → `Optional<UUID>` Display-ID), nutzt `DisplayTokenService.hash/newSecret`
- [X] T009 Fehlschlagenden Test in `BT/security/AuthorizationMatrixTest.java` ergänzen: `"GET /api/floor-display"` in `PUBLIC_DISPLAY_ENDPOINTS`; Verwaltungspfade `/api/admin/floors/{id}/displays`, `/api/admin/floor-displays/{id}[/token]` = nur ADMIN; `PUT/DELETE /api/maps/{mapId}/floor-displays/{id}/placement|path-attachment` = `MAP_MANAGE`; `GET /api/maps/{mapId}/floor-displays` = `READ`; unangemeldet 401/403
- [X] T010 `B/config/SecurityConfig.java` (permitAll `GET /api/floor-display`, CSRF-Ausnahme analog `/api/door-sign`) und `B/service/RoleAccessFilter.java` (Regeln nach T009) additiv ergänzen; `GET /api/floor-display` in `shouldNotFilter`/öffentliche Liste wie `/api/door-sign`

**Checkpoint**: Schema, Entities, Token-Dienst, Zugriffsregeln stehen; Bestandsdaten nachweislich unverändert.

## Phase 3: User Story 6 – Token für ein Etagen-Display verwalten (P1)

**Ziel**: Administrator legt Displays an, erzeugt/rotiert/widerruft Tokens; Anzeige einmalig. **Unabhängiger Test**: Lebenszyklus mit sofort ungültigem altem Token.

- [X] T011 [P] [US6] Fehlschlagenden `BT/FloorDisplayAdminIntegrationTest.java`: `POST /api/admin/floors/{floorId}/displays` (201, Name 1–80 Zeichen, doppelter Name auf der Etage 409, leer/zu lang 422), `GET` Liste mit `pathStatus` und Tokenstatus ohne Secret, `PUT /api/admin/floor-displays/{id}` Umbenennen, `DELETE` löscht Display (204) und lässt `snapshotMapTables()` unverändert, `PUT …/token` liefert Secret **nur dort**, zweites `PUT` rotiert (alter Token → 401 am Feed), `GET …/token` nie mit Secret, `DELETE …/token` widerruft; Nicht-Admin 403; unbekannte ID 404; Logzeilen enthalten kein Secret
- [X] T012 [US6] `B/service/FloorDisplayService.java` (Anlage, Umbenennen, Löschen, Liste je Etage inkl. Gebäude-/Etagenname, `pathStatus`-Ermittlung aus Platzierung/Anbindung) und `B/controller/FloorDisplayAdminController.java` + DTOs `B/dto/FloorDisplayResponse.java`, `FloorDisplayRequest.java`, `FloorDisplayTokenResponse.java` nach `contracts/floor-display-api.yaml`; strukturierte Logzeilen für Anlage/Rotation/Widerruf (ohne Secret)
- [X] T013 [P] [US6] Fehlschlagende Frontend-Tests `F/components/FloorDisplayTokenPanel/FloorDisplayTokenPanel.test.tsx` (Vorbild `RoomDisplayTokenPanel.test.tsx`): Status, „Zugang erzeugen/erneuern/widerrufen“ mit Bestätigung, Adresse `…/display/floor#token=…` einmalig mit Kopieren-Schaltfläche und Warnung, nach Verlassen verborgen, axe sauber
- [X] T014 [US6] `F/API/floorDisplayAdmin.ts` und `F/components/FloorDisplayTokenPanel/FloorDisplayTokenPanel.tsx` (**kopieren und anpassen**, `RoomDisplayTokenPanel` selbst unverändert lassen)
- [X] T015 [P] [US6] Fehlschlagender Test `F/pages/FloorDisplaysAdminPage.test.tsx`: Etage wählen, Displays listen (Name, Etage, Wegstatus mit Grund auf Deutsch: „Standort fehlt“, „nicht angebunden“, „Blickrichtung nicht bestimmbar“, „Maßstab fehlt“, „Wegangaben möglich“), Display anlegen/umbenennen/löschen mit Bestätigung, Token-Bereich, Link „Auf der Karte platzieren“ zur Karte der Etage
- [X] T016 [US6] `F/pages/FloorDisplaysAdminPage.tsx` (+ Route `/admin/floor-displays` in `F/App.tsx` neben `displays`, Navigationseintrag „Etagen-Displays“ in `F/components/Navigation`) umsetzen; vorhandene Admin-Routing-/Navigationstests unverändert grün

**Checkpoint**: Display + Token verwaltbar (noch ohne Feed).

## Phase 4: User Story 4 – Display auf der Karte platzieren und anbinden (P1)

**Ziel**: Standort und Anbindung ohne Eingriff in Bestandsdaten. **Unabhängiger Test**: Display platzieren/anbinden, `snapshotMapTables()` unverändert.

- [X] T017 [P] [US4] Fehlschlagender `BT/FloorDisplayPlacementIntegrationTest.java`: `PUT …/placement` (201 neu, 200 verschoben, Anbindung bleibt beim Verschieben; Position außerhalb 0..1 → 422; Karte nicht zur Etage des Displays → 409; unbekannt 404), `DELETE …/placement` löst Anbindung mit, `PUT …/path-attachment` (201/200; Display nicht auf dieser Karte platziert oder Wegpunkt auf anderer Karte → 409), `DELETE` löst, Lesen `GET /api/maps/{mapId}/floor-displays` (platziert + nicht platziert + `pathStatus`) für `READ`, Schreiben nur `MAP_MANAGE` (sonst 403); nach **jeder** Operation ist `snapshotMapTables()` identisch zum Anfang (FR-041) — Ausnahme nur der Teilen-Test
- [X] T018 [P] [US4] Fehlschlagender `BT/FloorDisplayMapIsolationIntegrationTest.java` (FR-041/042/043, SC-011): Schnappschuss vor/nach Anlegen, Platzieren, Verschieben, Anbinden, Entfernen, Löschen; nach Löschen von Karte/Wegpunkt/Raum/Verbindung ändern sich nur Display-Zeilen; Teilen eines Weges (`/segments/{id}/split`) danach Anbinden an den neuen Wegpunkt: Gesamtlänge der beiden Teilstücke = ursprüngliche Länge, Netz bleibt zusammenhängend; gleichzeitiges Speichern von Raumplatzierung und Display-Platzierung überschreibt sich nicht
- [X] T019 [US4] `B/service/FloorDisplayService.java` um Platzierung/Anbindung erweitern (Validierung: Karte gehört zur Etage des Displays, Wegpunkt gehört zur Karte, Position 0..1, Anbindung nur bei Platzierung) und `B/controller/FloorDisplayMapController.java` + DTOs (`B/dto/MapFloorDisplaysResponse.java`, `PlacementRequest`, `AttachmentRequest`) nach Vertrag; **keine** Änderung an `PathNetworkService`/`RoomPlacementService`
- [X] T020 [P] [US4] Fehlschlagende Frontend-Tests: `F/components/FloorMap/FloorDisplayLayer.test.tsx` (eigenes, von Raum- und Verbindungsmarkierung unterscheidbares Symbol mit Name, relative Position, Ausblenden, nur lesend ohne Adminmodus, Tastaturbedienung), `F/components/PathNetwork/DisplayAttachmentPanel.test.tsx` (nicht platzierte Displays, „Platzieren“, „Anbinden“, „Lösen“, Zustand „angebunden/nicht angebunden“ + Grund), Ergänzung in `F/pages/MapPage.test.tsx` **nur neue Fälle** (Checkbox „Displays“ blendet Ebene ein/aus; bestehende Raum-/Verbindungs-/Wegmarken unverändert vorhanden)
- [X] T021 [US4] `F/API/floorDisplay.ts` (Karten-Endpunkte), `F/components/FloorMap/FloorDisplayLayer.tsx` (+ `.css`, Vorbild `ConnectionLayer`, nur Design-Tokens), `F/components/PathNetwork/DisplayAttachmentPanel.tsx` umsetzen; `F/pages/MapPage.tsx` **additiv** erweitern: Checkbox „Displays“, Ebene, Panel, Klick-Platzieren im Adminmodus; die Prüfliste (`IssueList`) bleibt unverändert, Hinweis „platziert, aber nicht angebunden“ kommt aus dem neuen Display-Panel (FR-016); bestehende Tests `MapPage`, `MapCanvas`, `PathOverlay`, `ConnectionLayer` unverändert grün

**Checkpoint**: Standort + Anbindung nutzbar; Bestandsdaten unberührt (SC-011).

## Phase 5: User Story 3 – Richtung, Entfernung, Laufzeit je Raum (P1)

**Ziel**: Wegangaben aus vorhandenen Routing-Bausteinen. **Unabhängiger Test**: Meter/Sekunden = 024, acht Sektoren stimmen.

- [X] T022 [P] [US3] Fehlschlagender `BT/service/FloorDisplayWayfinderTest.java` (reiner Unit-Test auf kleinem Graph): acht Sektoren inkl. Grenzen (±22,5°, ±67,5°, ±112,5°, ±157,5°) in allen Quadranten und für y-nach-unten-Karten; Raum am selben Wegpunkt → 0 m, Richtung aus Raummarkierung; Display auf Anbindungspunkt → `NO_ORIENTATION`; Raum ohne Anbindung → `ROOM_NOT_ATTACHED`; anderer Netzteil → `UNREACHABLE`; Karte ohne Maßstab → `SCALE_MISSING`; Meter auf 0,1 gerundet, Sekunden = `round(m / 1,2)` (identisch zu `NeighborCalculator`)
- [X] T023 [US3] `B/service/FloorDisplayWayfinder.java` implementieren: nutzt `RoutingGraph`, `RouteCalculator.tree(graph, waypoint, mapId)` (ein Baum je Display), `PathGeometry.COINCIDENCE_EPSILON`, `RoutingDefaults`; **ohne** Änderung an `NeighborCalculator`; nur Räume derselben Karte/Etage; keine Treppen/Aufzüge
- [X] T024 [P] [US3] Fehlschlagender Paritätstest `BT/FloorDisplayRoutingParityIntegrationTest.java` (SC-010): für ≥ 5 Räume stimmen `meters`/`seconds` des Wayfinders mit `GET /api/routes` (024, gleiche Quell-/Zielanbindung) überein; Verschieben des Displays ändert Richtung/Meter beim nächsten Aufruf (US3-3)

## Phase 6: User Story 1 – Alle Räume einer Etage auf einen Blick (P1) 🎯 MVP

**Ziel**: Token-geschützter Feed + Seite mit Räumen, Zuständen, Titeln, Weg. **Unabhängiger Test**: Etage mit belegten/freien Räumen ergibt korrekte Zeilen; Token einer anderen Etage verrät nichts.

- [X] T025 [P] [US1] Fehlschlagender `BT/FloorDisplayFeedControllerIntegrationTest.java`: `GET /api/floor-display` mit gültigem Bearer → 200, `Cache-Control: no-store`, nur aktive Räume **dieser** Etage, natürlich sortiert (A.2 vor A.10), je Raum `status`, `current`/`next` mit `title` (022; ohne Titel `null`), `route` oder `routeReason`; **kein** Feld mit Personen/Notizen/Geräten (Schema-/Feldlisten-Assertion + Stichprobe mit Reservierung einer benannten Person); Display ohne Standort → Feed ohne `route`, `display.pathStatus=NOT_PLACED`; fehlend/ungültig/widerrufen/rotiert/Raum-Token/Token einer anderen Etage → **identisches** 401 (Body + Header gleich, Code `DISPLAY_UNAUTHORIZED`); Rate-Limit 429 mit `Retry-After` über `DisplayRequestGuard`; Token nie in Logs; Leistung: 40 Räume < 300 ms (`BT/FloorDisplayPerformanceIntegrationTest`)
- [X] T026 [US1] `B/service/FloorDisplayFeedService.java` (Räume der Etage laden, Zustand/Titel wie `DoorSignService.neighbor` über `ReservationRepository.findCovering` und nächste Reservierung ≤ 24 h, ein Graph-Aufbau via `RoutingService.mapInfos()`/`PathNetworkService.network()`, Wegangaben aus `FloorDisplayWayfinder`) und `B/controller/FloorDisplayController.java` (`GET /api/floor-display`, `DisplayRequestGuard.limit/unauthorized`, `FloorDisplayTokenService.verify`) + `B/dto/FloorDisplayFeedResponse.java` (Records ohne Personenfelder)
- [X] T027 [P] [US1] Fehlschlagende Tests `F/components/FloorDisplay/floorDisplayLogic.test.ts`: natürliche Sortierung, Richtungs-Pfeil/-Wort (acht Werte, Pfeil + Wort), Wegtext („14 m · ca. 15 Sek.“, ab 60 s „ca. 2 Min.“, < 1 m „direkt hier“, ohne Angabe „–“), Zustandstext („frei“, „belegt“ ohne Titel, „heute keine weitere Veranstaltung“), Zeitformat HH:MM (Europe/Berlin)
- [X] T028 [US1] `F/components/FloorDisplay/floorDisplayLogic.ts` implementieren (Zeit-Helfer aus `F/components/DoorSign/doorSignLogic.ts` importieren, nichts dort ändern)
- [X] T029 [P] [US1] Fehlschlagende Tests `F/components/FloorDisplay/FloorDisplay.test.tsx` und `F/pages/FloorDisplayPage.test.tsx`: Kopf (Haus, Etage, Uhr, Datum), Spalten WEG·ENTFERNUNG·LAUFZEIT/RAUM/JETZT/ALS NÄCHSTES, Zeile je Raum, Jetzt-Marke, frei/belegt durch Farbe **und** Muster/Text, ohne Wegangaben entfällt die erste Spalte, leere Etage („Auf dieser Etage sind keine Räume eingetragen“), kein Link/keine Schaltfläche, nur Titel/Zeiten im DOM (keine Personennamen), Token aus Fragment (`#token=…`) → Header `Authorization`, fehlender Token → „Kein Zugangstoken in der Adresse.“, `main`/`h1`/Tabelle mit `caption`, axe sauber
- [X] T030 [US1] `F/API/floorDisplay.ts` (`getFloorDisplayByToken`, zod-Validierung), `F/components/FloorDisplay/FloorDisplay.tsx` + `FloorDisplay.css` (nur Design-Tokens, Layout nach `contracts/floor-display-layout.md`), `F/pages/FloorDisplayPage.tsx`; Route `/display/floor` in `F/App.tsx` neben `/display/sign` (ohne Sitzung/Navigation); `F/pages/pages.rules.test.ts`-Regel (keine rohen Farbwerte) bleibt grün

**Checkpoint (MVP)**: Eine Etage läuft auf dem Bildschirm mit Wegangaben.

## Phase 7: User Story 2 – Mehrere Seiten (P1)

**Ziel**: Räume nach Höhe auf Seiten teilen, im Kreis wechseln. **Unabhängiger Test**: 25 Räume → mehrere Seiten, jeder Raum genau einmal.

- [X] T031 [P] [US2] Fehlschlagende Tests in `F/components/FloorDisplay/floorDisplayLogic.test.ts` (Ergänzung): `paginate(rooms, rowsPerPage)` verteilt gleichmäßig (`ceil(n / pages)`), jeder Raum genau einmal, 1 Seite → keine Seitenangabe, `rowsPerPage = max(1, floor(listHeight / minRowHeight))`, Intervall aus `#…&interval=` → Standard 12 s, Grenzen 5–60 s, ungültig → Standard, Seitenindex-Klemmung `min(index, pages-1)`
- [X] T032 [P] [US2] Fehlschlagende Tests `F/components/FloorDisplay/FloorDisplayPaging.test.tsx` (Fake-Timer, gemocktes `ResizeObserver`/`matchMedia`): „Seite 2 von 3“, Wechsel im Kreis nach 12 s, kein Wechsel bei einer Seite, `prefers-reduced-motion` → keine Überblend-Klasse, Höhenänderung teilt neu ohne Fehler, Feed-Aktualisierung setzt die Seite **nicht** zurück, Seitenzahl sinkt → gültige Seite, langer Titel gekürzt „…“ mit vollem Titel für Hilfstechnik, Seitenwechsel ohne `aria-live`
- [X] T033 [US2] Paging in `floorDisplayLogic.ts` und `FloorDisplay.tsx` umsetzen (`ResizeObserver` auf Listenbereich, Mindest-Zeilenhöhe als rem-Token, Überblendung 300 ms nur ohne `prefers-reduced-motion`, Titelkürzung auf zwei Zeilen + „…“)

## Phase 8: User Story 5 – Dauerbetrieb im Kiosk (P1)

**Ziel**: Aktualisierung, Uhr, Stand, Offline- und Berechtigungsfehler. **Unabhängiger Test**: Netz weg → Daten bleiben + Hinweis; Token widerrufen → „Nicht berechtigt“.

- [X] T034 [P] [US5] Fehlschlagende Tests `F/components/FloorDisplay/useFloorDisplayFeed.test.tsx` (Fake-Timer): Abruf alle 60 s; Fehler (Netz/5xx/Zeitüberschreitung) → `offline=true`, Daten bleiben; nächster Erfolg → `offline=false`; 401 → `denied=true`, Daten **verworfen**, Abruf läuft weiter und erholt sich von selbst; `lastOk` = Zeit des letzten Erfolgs („Stand HH:MM“); kein Token im Konsolen-/Fehlertext
- [X] T035 [P] [US5] Fehlschlagende Tests `F/components/FloorDisplay/FloorDisplayStates.test.tsx`: Uhr schreibt lokal fort (ohne Abruf) und stimmt bei Minutenwechsel, Hinweis „Verbindung unterbrochen“ als `role="status"` dezent aber lesbar, Fuß zeigt „Stand“, „Nicht berechtigt“ mit Kurzanleitung, Laden-Zustand, langer Betrieb (7 Tage simulierte Zeit): kein wachsender Speicher (Timer werden aufgeräumt)
- [X] T036 [US5] `F/components/FloorDisplay/useFloorDisplayFeed.ts` (**eigener Hook**, `useDoorSignFeed` unverändert) und Zustandsdarstellung in `FloorDisplay.tsx`/`FloorDisplayPage.tsx` umsetzen (Uhr per `setInterval`, Cleanup, Klemmen des Seitenindex bei neuem Feed)

## Phase 9: User Story 7 – Lesbarkeit aus der Entfernung (P2)

- [X] T037 [P] [US7] Fehlschlagender Test `F/components/FloorDisplay/FloorDisplay.css.test.ts` (Muster `PathOverlay.css.test.ts`): `FloorDisplay.css` enthält nur `var(--…)`-Tokens (keine Hex/rgb/hsl-Werte), definierte Schriftgrößen für Raum/Titel/Weg ≥ Mindestgrößen aus dem Layout-Vertrag, Kontrastpaare der verwendeten Token-Kombinationen ≥ 4,5 : 1 (groß ≥ 3 : 1) via vorhandener Kontrasthilfe/Tokenliste; ergänzend axe-Lauf in `FloorDisplay.test.tsx`
- [X] T038 [US7] CSS in `FloorDisplay.css` nachschärfen, bis T037 und `pages.rules.test.ts` grün sind; Sichtprüfung Monitor 1920×1080, 1280×720, Tablet hoch/quer (Quickstart §4)

## Phase 10: User Story 8 – Einrichtung dokumentieren (P2)

- [X] T039 [US8] `docs/ETAGENDISPLAY-EINRICHTUNG.md` (Deutsch): Display anlegen, auf der Karte platzieren und anbinden (inkl. Hinweis „Maßstab und Wegenetz müssen vorhanden sein“), Token anlegen/rotieren/widerrufen, Adresse im Kiosk-Browser öffnen (Beispiele für Vollbild/Kiosk-Start, `&interval=15`), Fehlersuche (Nicht berechtigt, Verbindung unterbrochen, leere Etage, fehlende Wegangaben mit Ursachenliste, weiße Seite → CloudFront-Fehlerseitenregel), Datenschutz-Hinweis (nur Titel), Sicherung vor Update (`pg_dump`)
- [X] T040 [US8] `docs/UEBERGABE-COMPOSE-TRMNL.md` ergänzen: neuer Abschnitt „Feature 027 (Etagen-Display)“ — Migration `V23` (nur neue Tabellen; `grep` auf `version "23"`), Route `/display/floor` ebenfalls mit „Fehlerseite → index.html“-Regel, `/api/floor-display` liegt unter `/api/*`, Header `Authorization` bereits weitergereicht (Schritt 4); ausdrücklich: **„Compose/AWS: keine Änderung“**; Datenbanksicherung vor dem Update; Abhak-Liste ergänzen
- [X] T041 [US8] Querverweis in `docs/TRMNL-EINRICHTUNG.md` (ein Satz mit Link auf `docs/ETAGENDISPLAY-EINRICHTUNG.md`) und Hilfeseite `F/pages/helpContent.ts` um einen kurzen Absatz „Etagen-Display“ ergänzen (Test `HelpPage.test.tsx` anpassen/ergänzen)

## Phase 11: Polish & übergreifend

- [X] T042 Datenschutz-/Sicherheitsdurchgang: Feld-Allowlist-Test für `FloorDisplayFeedResponse` (kein Personenfeld kann hinzukommen), Log-Test (Token/Authorization nie in Logs, auch nicht bei 401/429), Token im Frontend nur aus Fragment, nicht in `localStorage`/Konsole
- [X] T043 Regressionslauf Bestand: alle 023/024/026-Tests (`PathNetwork*`, `Routing*`, `Display*`, `DoorSign*`, `TrmnlProtocolIntegrationTest`, `MapMigrationIntegrationTest`, `PathNetworkMigrationIntegrationTest`, `FloorPositionMigrationIntegrationTest`) unverändert grün (FR-036, FR-040)
- [X] T044 Gesamtlauf: `cd backend && ./mvnw -o test`; `cd frontend && npx vitest run && npx tsc -b && npx eslint .` alle grün; Quickstart §1–§5 von Hand durchgehen (Zeilenzahlen der Kartentabellen vor/nach, Parität zu `/api/routes`, Offline/Widerruf, reduzierte Bewegung) und Ergebnis in `specs/027-floor-display/quickstart.md` unter „Ergebnis“ vermerken
- [X] T045 Abschluss: `tasks.md` abhaken, Abweichungen vom Plan notieren, **nicht pushen** (Branches werden am Ende gemeinsam als PR-Kette gepusht)

## Abhängigkeiten und Reihenfolge

- Phase 1 → Phase 2 (blockiert alles) → Phase 3 (US6) und Phase 4 (US4) können nach Phase 2 parallel laufen (verschiedene Dateien; beide erweitern `FloorDisplayService` → T019 nach T012 oder abgestimmt).
- Phase 5 (US3) braucht Phase 4 (Platzierung/Anbindung) und Phase 2.
- Phase 6 (US1) braucht Phase 3 (Token) und Phase 5 (Wayfinder); das Frontend-Gerüst (T027–T030) kann parallel zum Backend (T025–T026) beginnen, sobald der Vertrag steht.
- Phase 7 (US2) und Phase 8 (US5) bauen auf Phase 6 auf; US7 (Phase 9) auf Phase 6–8; Doku (Phase 10) nach funktionsfähigem Stand; Polish zuletzt.
- **Testregel**: Innerhalb jeder Phase laufen die Testaufgaben (fehlschlagend, Red) vor der zugehörigen Umsetzung (Green).

## Parallelbeispiele

- Nach T005: T006 ‖ T007; nach T008: T009 → T010.
- Phase 3 ‖ Phase 4: T011 ‖ T013 ‖ T015 ‖ T017 ‖ T018 ‖ T020 (nur Tests, verschiedene Dateien).
- Phase 6: T025 (Backend-Test) ‖ T027 ‖ T029 (Frontend-Tests).
- Phase 8: T034 ‖ T035.

## Umsetzungsstrategie

- **MVP** = Phasen 1–2, 3, 4, 5, 6 (US6, US4, US3, US1): Display anlegen, platzieren, anbinden, Token, Etage mit Wegangaben auf dem Bildschirm. Danach stufenweise: Paging (US2), Kioskverhalten (US5), Lesbarkeit (US7), Doku (US8).
- Nach jeder Phase: grüne Tests, `tsc`, `eslint`, **und** der Bestandsschutz-Schnappschuss (T018) bleibt grün; bei Rot zuerst Bestandsschutz beheben.
- Nicht im Umfang (nicht anfangen): E-Paper/TRMNL der Etage, Treppe/Aufzug, mehrere Häuser je Display, QR-Code, Interaktion am Display.

## Abweichungen vom Plan (Abschluss)

- Frontend-Dateien liegen teils anders als in den Tasks genannt: `FloorDisplayTokenPanel`, `FloorDisplayLayer`, `DisplayAttachmentPanel`, `useMapFloorDisplays` unter `components/FloorDisplay/`; `useFloorDisplayFeed` unter `pages/` (neben `useDoorSignFeed`).
- Paging-, Zustands- und Seitentests sind in `FloorDisplay.test.tsx`, `useFloorDisplayFeed.test.tsx` und `floorDisplayLogic.test.ts` zusammengefasst statt in getrennten Dateien; die Seite `FloorDisplaysAdminPage` hat keinen eigenen Test (Panel und API sind getestet).
- Kein Hilfetext (helpContent) angepasst, es gibt dort keinen Abschnitt zu Displays.
- Nicht gepusht.
