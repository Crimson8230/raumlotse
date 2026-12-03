---
description: "Tasks for feature 028 – Wegbeschreibung vom Gebäudeeingang zum Raum"
---

# Tasks: Wegbeschreibung vom Gebäudeeingang zum Raum

**Input**: `specs/028-entrance-room-directions/` (plan.md, spec.md, research.md, data-model.md, contracts/directions-api.yaml, quickstart.md)

**Tests**: Pflicht (Verfassung I, Test zuerst): Jede Umsetzungsaufgabe wird von einer fehlschlagenden Testaufgabe derselben Phase eingeleitet; der Test muss vor der Umsetzung rot gesehen werden. Befehle: `cd backend && ./mvnw -o test`, `cd frontend && npx vitest run && npx tsc -b && npx eslint .`.

**Pfade**: Backend `backend/src/main/java/at/mci/igp/raumlotse/` (`B/`), Backend-Tests `backend/src/test/java/at/mci/igp/raumlotse/` (`BT/`), Frontend `frontend/src/` (`F/`). Oberfläche und Doku auf Deutsch.

**Nicht pushen.** Branch `028-entrance-room-directions`. Migration `V24` (letzte vorhandene: `V23__floor_displays.sql`).

**Bestandsschutz (Leitplanke für ALLE Aufgaben)**: Keine Änderung an `V1…V23`, an bestehenden Tabellen/Entities, an `NetworkWideResponse`/`MapNetworkResponse`/`PathIssuesResponse`, an `RoutingGraph`, `RouteCalculator`, `RouteFinder`, `NeighborCalculator`, `FloorDisplayWayfinder`, `PathOverlay`, `ConnectionLayer`, `AttachmentPanel`. Nur ergänzen (neue Dateien; in `MapPage.tsx`, `RoomDetailPage.tsx`, `RoleAccessFilter`, `AuthorizationMatrixTest` nur additive Zeilen). Bestehende Tests bleiben unverändert grün.

## Phase 1: Setup

- [X] T001 Prüfen, dass `git branch --show-current` = `028-entrance-room-directions`; Grundlinie festhalten: `cd backend && ./mvnw -o test` und `cd frontend && npx vitest run && npx tsc -b && npx eslint .` (Ergebnis in der PR-Notiz)
- [X] T002 [P] Zod-Schemas und Typen `F/types/directions.ts` streng nach `contracts/directions-api.yaml`: `Directions` (`available`, `reason` = `NO_ENTRANCE|ENTRANCE_NOT_ATTACHED|ROOM_NOT_ATTACHED|SCALE_MISSING|NOT_CONNECTED|NO_ACCESSIBLE_ROUTE`, `distanceMeters`, `walkingSeconds`, `steps`), `Step` (`type` = `WALK|FLOOR_CHANGE|ARRIVE`, `direction` = `STRAIGHT|LEFT|RIGHT`, `connectionType` = `STAIRS|ELEVATOR`, `doorSide` = `LEFT|RIGHT`), `Entrance` (`id`, `buildingId`, `mapId`, `x`, `y`, `waypointId` nullable, `attached`)
- [X] T003 [P] Testhilfe `BT/EntranceIntegrationSupport.java` (erbt von `RoutingIntegrationSupport`): legt Gebäude mit zwei Etagen (Erdgeschoss `position` 0), Karten mit Maßstab, Wegnetz (Gang mit Abzweig, Treppe und Aufzug als angebundene Verbindung), platzierte und angebundene Räume an; Hilfsmethode `snapshotMapTables()` liefert je Bestandstabelle (`floor_map`, `room_placement`, `connection`, `connection_point`, `path_waypoint`, `path_segment`, `map_reference_segment`, `room_path_attachment`, `connection_point_path_attachment`, `floor_display_placement`) Zeilenanzahl und Inhalts-Hash

## Phase 2: Foundational (blockiert alle Geschichten)

- [X] T004 Fehlschlagenden `BT/BuildingEntranceMigrationTest.java`: (a) Flyway auf Ziel `23`, Seed mit Karten, Platzierungen, Verbindungen, Wegpunkten, Wegen, Maßstab, Anbindungen, Etagen-Displays; Migration auf `24`; `snapshotMapTables()` vorher = nachher; (b) `building_entrance.building_id` UNIQUE, NOT NULL, `ON DELETE CASCADE`; (c) `x`,`y` `NUMERIC(6,5)` NOT NULL mit CHECK 0..1; (d) `map_id` NOT NULL, `ON DELETE CASCADE`; (e) `waypoint_id` nullable, nur Wegpunkte derselben Karte (FK `(waypoint_id, map_id)` → `path_waypoint(id, map_id)`); (f) Kaskaden: Wegpunkt löschen → nur `waypoint_id` wird NULL, Zeile bleibt; Karte löschen → Zeile weg; Gebäude löschen → Zeile weg
- [X] T005 `backend/src/main/resources/db/migration/V24__building_entrance.sql` nach `data-model.md`: **nur `CREATE TABLE`/`CREATE INDEX`** (`building_entrance` mit `id` UUID PK, `building_id` UUID NOT NULL UNIQUE, `map_id` UUID NOT NULL, `x`/`y` NUMERIC(6,5) NOT NULL CHECK 0..1, `waypoint_id` UUID NULL, `created_at` TIMESTAMPTZ NOT NULL, `UNIQUE (id, map_id)`, FK `(waypoint_id, map_id)` → `path_waypoint(id, map_id)` `ON DELETE SET NULL (waypoint_id)`, Index auf `map_id`); kein `ALTER`/`UPDATE`/`DELETE` an Bestand; Migrations-Versionstest in `BT/` anpassen, falls V23 dort als höchste Version erwartet wird
- [X] T006 [P] `B/domain/BuildingEntrance.java` (Getter, `moveTo(x, y)`, `attachTo(waypointId)`, `detach()`) und `B/repository/BuildingEntranceRepository.java` (`findByBuildingId`, `findByMapId`); Muster `FloorDisplayPlacement`/`RoomPlacement`
- [X] T007 Fehlschlagenden Test in `BT/security/AuthorizationMatrixTest.java`: `GET /api/rooms/{id}/directions` und `GET /api/maps/{id}/entrance` = `READ`; `PUT/DELETE /api/maps/{id}/entrance` und `…/entrance/path-attachment` = `MAP_MANAGE`; unangemeldet 401
- [X] T008 `B/service/RoleAccessFilter.java` additiv um die Regeln aus T007 ergänzen

**Checkpoint**: Schema, Entity, Zugriffsregeln stehen; Bestandsdaten nachweislich unverändert.

## Phase 3: User Story 2 – Eingang pro Gebäude festlegen (P1)

**Ziel**: Administrator setzt, verschiebt, entfernt und bindet den Eingang. **Unabhängiger Test**: Eingang auf Erdgeschoss-Karte setzen und anbinden; zweiten Eingang und Obergeschoss ablehnen.

- [X] T009 [P] [US2] Fehlschlagenden `BT/BuildingEntranceIntegrationTest.java`: `PUT /api/maps/{mapId}/entrance` → 201 neu, 200 beim Verschieben (Anbindung bleibt erhalten); Karte einer Etage mit `position` ≠ 0 → 409 `ENTRANCE_NOT_GROUND_FLOOR`; Gebäude hat Eingang bereits auf anderer Karte → 409 `ENTRANCE_EXISTS`; `x`/`y` außerhalb 0..1 → 422; `GET` → 200 oder 204 (kein Eingang auf dieser Karte); `PUT …/path-attachment` → 200, Wegpunkt anderer Karte → 409, unbekannt → 404; `DELETE …/path-attachment` → 204; `DELETE …/entrance` → 204, danach `GET` 204; Nicht-`MAP_MANAGE` → 403 bei Schreiben; `attached`-Flag korrekt; `snapshotMapTables()` ändert sich nur um die Eingangszeile (Isolation)
- [X] T010 [US2] `B/service/BuildingEntranceService.java` (Regeln: Etage der Karte hat `position == 0`; höchstens ein Eingang je Gebäude; Anbindung nur an Wegpunkt derselben Karte; strukturierte Logzeilen ohne Personendaten), `B/controller/BuildingEntranceController.java` und DTOs `B/dto/EntranceResponse.java`, `EntrancePositionRequest.java` (Bean Validation: `x`,`y` 0..1) nach `contracts/directions-api.yaml`
- [X] T011 [P] [US2] Fehlschlagende Frontend-Tests `F/components/FloorMap/EntranceLayer.test.tsx` (Symbol an Position, eigenes Symbol, zuschaltbar, stört Raum- und Verbindungsmarker nicht) und `F/components/PathNetwork/EntrancePanel.test.tsx` (Setzen, Verschieben, Entfernen, Anbinden, Status „nicht angebunden“, Hinweis „nicht im Erdgeschoss“ bei Ablehnung, nur für Administratoren bedienbar, axe)
- [X] T012 [P] [US2] `F/API/entrance.ts` (`getEntrance`, `putEntrance`, `deleteEntrance`, `putEntranceAttachment`, `deleteEntranceAttachment`) mit Test `F/API/entrance.test.ts` (zod-Parsing, 204 → `null`)
- [X] T013 [US2] `F/components/FloorMap/EntranceLayer.tsx` (+ `EntranceLayer.css`, nur Design-Tokens, keine rohen Farbwerte) und `F/components/PathNetwork/EntrancePanel.tsx` nach Vorbild `F/components/FloorDisplay/FloorDisplayLayer.tsx` und `DisplayAttachmentPanel.tsx`; in `F/pages/MapPage.tsx` nur additiv Ebenenschalter „Eingang“ und Panel einbinden; `MapPage.test.tsx` unverändert grün

**Checkpoint**: Eingang ist setzbar und angebunden; Karteneditor-Bestand unverändert.

## Phase 4: User Story 1 – Wegbeschreibung beim Raum lesen (P1) 🎯 MVP

**Ziel**: Raumansicht zeigt „Weg vom Eingang“ mit Schritten, Strecke und Zeit. **Unabhängiger Test**: Raum öffnen, Schrittliste mit Gesamtstrecke und -zeit prüfen; Fehlergründe prüfen.

- [X] T014 [P] [US1] Fehlschlagenden `BT/service/EntranceDirectionsBuilderTest.java` auf handgebauten Graphen: gerader Gang mit Zwischenwegpunkten → ein `WALK`-Schritt mit summierten Metern; Abbiegung ≥ 30° → `LEFT`/`RIGHT` (y-Achse nach unten beachtet), < 30° → zusammengefasst; erster Schritt `STRAIGHT`; Etagenwechsel → eigener `FLOOR_CHANGE`-Schritt mit `connectionType`, `connectionName`, `targetFloorName`, danach beginnt die Blickrichtung neu (`STRAIGHT`); letzter Schritt `ARRIVE` mit `roomName` und `doorSide` (`LEFT`/`RIGHT`, `null` wenn Betrag des Kreuzprodukts unter Schwelle); Raum am Eingangs-Wegpunkt → nur `ARRIVE`, 0 m; Meter je Schritt summieren auf `distanceMeters` (Rundung auf 0,1 wie `RouteFinder.toRoute`)
- [X] T015 [P] [US1] Fehlschlagenden `BT/DirectionsIntegrationTest.java`: `GET /api/rooms/{id}/directions` → 200 `available=true` mit Schritten, Strecke, Zeit; Raum ohne Eingang im Gebäude → `NO_ENTRANCE`; Eingang nicht angebunden → `ENTRANCE_NOT_ATTACHED`; Raum nicht platziert/angebunden → `ROOM_NOT_ATTACHED`; Karte ohne Maßstab → `SCALE_MISSING`; getrenntes Netz → `NOT_CONNECTED`; in all diesen Fällen `steps` leer, `distanceMeters`/`walkingSeconds` null; unbekannter Raum → 404; unangemeldet → 401; Eingang eines anderen Gebäudes wird nie genutzt; Löschen des Eingangs wirkt beim nächsten Aufruf (keine veralteten Daten); Logzeile `directions_unavailable reason=…` ohne Personendaten
- [X] T016 [P] [US1] Fehlschlagenden `BT/DirectionsRoutingParityIntegrationTest.java`: Strecke und Zeit von `/api/rooms/{id}/directions` = Ergebnis von `/api/routes` zwischen einem Raum am Eingangs-Wegpunkt und dem Zielraum (FR-009), auch über Etagen; Test `BT/DirectionsPerformanceIntegrationTest.java`: 500 Wegpunkte je Etage × 5 Etagen in unter 1 s
- [X] T017 [US1] `B/service/EntranceDirectionsBuilder.java` (rein, ohne Datenzugriff; Pfad aus `RouteCalculator.Path` + `RoutingGraph` → Schrittliste nach `research.md` R5) und DTOs `B/dto/DirectionsResponse.java`, `DirectionStepResponse.java`
- [X] T018 [US1] `B/service/DirectionsService.java` (`@Transactional(readOnly = true)`: Raum laden (404), Gebäude über Raumplatzierung → Karte → Etage → Gebäude, Eingang des Gebäudes laden, `RoutingGraph.build` + `RouteCalculator.shortest`, Gründe wie `RouteFinder` plus `NO_ENTRANCE`/`ENTRANCE_NOT_ATTACHED`, Eingang auf Etage mit `position` ≠ 0 → `NO_ENTRANCE`) und `B/controller/DirectionsController.java` (`GET /api/rooms/{roomId}/directions`, `accessibleOnly` default `false`)
- [X] T019 [P] [US1] Fehlschlagenden Test `F/components/Directions/directionText.test.ts`: deutsche Sätze je Schritt („Gehen Sie 25 m geradeaus.“, „Biegen Sie links ab und gehen Sie 12 m.“, „Nehmen Sie den Aufzug in den 2. Stock.“, „Der Raum {Name} liegt rechts.“; ohne `doorSide`: „Sie haben {Name} erreicht.“), Stichwortform („25 m geradeaus“, „links, 12 m“, „Aufzug → 2. Stock“), Minutenformat (aufrunden, unter 1 Minute → „unter 1 Minute“), Texte je `reason` („Kein Eingang festgelegt“, „Eingang nicht angebunden“, „Raum nicht angebunden“, „Maßstab fehlt“, „Kein Weg gefunden“, „Kein barrierefreier Weg“)
- [X] T020 [P] [US1] Fehlschlagenden Test `F/components/Directions/RoomDirections.test.tsx` (RTL + axe): Laden, geordnete Liste (`<ol>`), Gesamtstrecke und Zeit, Fehlergrund statt Liste ohne Zeitangabe, Netzwerkfehler mit `ErrorMessage`, Umschalter Sätze/Stichworte; Test in `F/pages/RoomDetailPage.test.tsx` (additiv): Abschnitt „Weg vom Eingang“ erscheint, bestehende Tests bleiben grün
- [X] T021 [US1] `F/API/directions.ts` (`getRoomDirections(roomId, accessibleOnly)` mit zod, Muster `F/API/routing.ts`), `F/components/Directions/useRoomDirections.ts`, `directionText.ts`, `RoomDirections.tsx`, `RoomDirections.css` (nur Design-Tokens, `pages.rules.test.ts` bleibt grün); in `F/pages/RoomDetailPage.tsx` nur additiv unter dem Raumüberblick einbinden

**Checkpoint**: MVP – Eingang setzen (US2) und Beschreibung lesen (US1) funktionieren Ende-zu-Ende.

## Phase 5: User Story 3 – Barrierefreie Variante (P2)

**Ziel**: Option „barrierefrei“ nutzt nur Aufzüge. **Unabhängiger Test**: Schalter aktivieren, nur Aufzugsschritte oder Meldung.

- [X] T022 [P] [US3] Fehlschlagende Backend-Tests in `BT/DirectionsIntegrationTest.java` (additiv): `accessibleOnly=true` → nur `ELEVATOR`-Schritte, Strecke/Zeit wie `/api/routes?accessibleOnly=true`; nur Treppe vorhanden → `available=false`, `reason=NO_ACCESSIBLE_ROUTE`, kein Treppenschritt; Raum auf derselben Etage → unverändert
- [X] T023 [US3] `B/service/DirectionsService.java` um `accessibleOnly` ergänzen (Graph mit `accessibleOnly=true`, Fallprüfung auf `NO_ACCESSIBLE_ROUTE` wie `RouteFinder`)
- [X] T024 [P] [US3] Fehlschlagender Test in `F/components/Directions/RoomDirections.test.tsx` (additiv): Schalter „Barrierefrei (nur Aufzüge)“ lädt neu mit `accessibleOnly=true`, Meldung „Kein barrierefreier Weg“ bei `NO_ACCESSIBLE_ROUTE`, Schalter per Tastatur bedienbar
- [X] T025 [US3] Schalter in `F/components/Directions/RoomDirections.tsx` und `useRoomDirections.ts` umsetzen; Zustand nur lokal (nicht gespeichert)

## Phase 6: Polish & Cross-Cutting

- [X] T026 [P] Isolationstest `BT/BuildingEntranceIsolationIntegrationTest.java`: `snapshotMapTables()` vor/nach Setzen, Verschieben, Anbinden, Lösen, Entfernen des Eingangs sowie nach Löschen von Karte/Wegpunkt/Gebäude – nur Eingangszeilen ändern sich (Quickstart Schritt 6)
- [X] T027 [P] Hilfetext ergänzen in `F/pages/helpContent.ts` (Eingang setzen, Wegbeschreibung lesen, barrierefrei) und Abschnitt im Admin-Handbuch unter `docs/` (kurz: Eingang nur im Erdgeschoss, ein Eingang je Gebäude, Anbindung nötig); `HelpPage.test.tsx` bleibt grün
- [ ] T028 Gesamtlauf (automatisiert erledigt: Backend 1124 Tests, Frontend 793 Tests, `tsc -b`, ESLint grün; **offen**: manuelle Validierung nach `quickstart.md` im laufenden System): `cd backend && ./mvnw -o test`; `cd frontend && npx vitest run && npx tsc -b && npx eslint .`; manuelle Validierung nach `quickstart.md` Schritte 1–6; Ergebnisse (Zeit, ggf. Abweichungen) in der PR-Notiz festhalten
- [X] T029 Prüfen: keine geänderten Zeilen in `V1…V23`, `RoutingGraph`, `RouteCalculator`, `RouteFinder`, `NeighborCalculator` (`git diff main --stat -- <Pfade>` leer); PR-Beschreibung nennt: neue Tabelle, Migration `V24`, keine neue Abhängigkeit

## Dependencies & Execution Order

- Phase 1 → Phase 2 (blockiert alles) → Phase 3 (US2) und Phase 4 (US1) → Phase 5 (US3) → Phase 6.
- **US1 hängt für den End-zu-End-Test von US2 ab** (Eingang muss existieren), die Backend-Tests T014–T018 kommen aber mit direkt angelegten Daten aus T003 aus und können parallel zu Phase 3 laufen.
- US3 baut auf `DirectionsService` (T018) und `RoomDirections` (T021) auf.
- Innerhalb jeder Phase: Test-Aufgaben vor den zugehörigen Umsetzungsaufgaben (T009 → T010, T011/T012 → T013, T014–T016 → T017/T018, T019/T020 → T021, T022 → T023, T024 → T025).

## Parallel Examples

- Phase 1: T002 ‖ T003.
- Phase 2: T006 ‖ (T004 → T005); T007 vor T008.
- Phase 3: T009 ‖ T011 ‖ T012; danach T010, T013.
- Phase 4: T014 ‖ T015 ‖ T016 ‖ T019 ‖ T020; danach T017 → T018 und T021.
- Phase 5: T022 ‖ T024.
- Phase 6: T026 ‖ T027.

## Implementation Strategy

1. **MVP**: Phase 1–2, dann US2 (Eingang) und US1 (Beschreibung); damit ist der Kernnutzen testbar und demonstrierbar.
2. **Inkrement 2**: US3 (barrierefrei), klein und unabhängig.
3. **Abschluss**: Polish, Isolations- und Gesamtlauf. Nicht pushen; Branchkette und PR werden gesondert entschieden.
