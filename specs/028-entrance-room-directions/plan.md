# Implementation Plan: Wegbeschreibung vom Gebäudeeingang zum Raum

**Branch**: `028-entrance-room-directions` | **Date**: 2026-12-03 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification `specs/028-entrance-room-directions/spec.md`; baut auf 012 (Karten, Platzierung), 023 (Wegenetz, Anbindung), 024 (Routing, Gehzeit, Stockwerkreihenfolge) und 027 (Muster für Kartenmarkierung mit Anbindung) auf.

## Summary

Pro Gebäude gibt es höchstens einen **Eingang**: eine Kartenmarkierung auf dem Plan des Erdgeschosses (unterste Etage, `floor.position = 0`), die wie ein Raum an einen Wegpunkt angebunden wird. Ein neuer, nur lesender Endpunkt `GET /api/rooms/{roomId}/directions` berechnet mit den vorhandenen Bausteinen von 024 (`RoutingGraph`, `RouteCalculator.shortest`, `RoutingDefaults`) die kürzeste Route vom Eingang des Raum-Gebäudes zum Raum und verdichtet sie zu **strukturierten Schritten** (Gehen mit Richtung und Meter, Stockwerkswechsel mit Art und Zielstockwerk, Ankunft mit Türseite). Das Frontend formuliert daraus deutsche Sätze und zeigt sie in der Raumansicht als Abschnitt „Weg vom Eingang“ mit Gesamtstrecke und -zeit sowie Schalter „barrierefrei“. Administratoren setzen und binden den Eingang im Karteneditor (eigene zuschaltbare Ebene).

Nichts am Bestand ändert sich: Migration nur additiv, keine bestehenden Antwortformen geändert, `RoutingGraph`/`NeighborCalculator`/`RouteFinder` nur gelesen.

## Technical Context

**Language/Version**: Java 21 / Spring Boot; TypeScript (strict) / React, Vite

**Primary Dependencies**: Nur Bestehendes (Spring Web/Security/JPA, Flyway, zod, Vitest/RTL, axe, Testcontainers). **Keine neue Bibliothek.**

**Storage**: PostgreSQL 17. `V24__building_entrance.sql` legt die Tabelle `building_entrance` an (nur `CREATE`). Wegbeschreibungen werden zur Anfragezeit berechnet, nicht gespeichert.

**Testing**: Backend: Unit (Schrittverdichtung, Abbiegewinkel, Türseite, Gründe) auf handgebauten Graphen; Parität zu `RouteFinder` (Meter/Sekunden identisch); MockMvc/Testcontainers (Eingang CRUD, Eindeutigkeit je Gebäude, nur Erdgeschoss, Berechtigungen, Kaskaden, Migration auf Bestandsdaten). Frontend: Vitest/RTL (Textbildung, Fehlergründe, Schalter barrierefrei), axe, Kartenebene und Eingangspanel.

**Target Platform**: Docker Compose und Browser-SPA (unverändert).

**Project Type**: Full-stack-Webanwendung (kein neuer Dienst).

**Performance Goals**: Wegbeschreibung < 1 s bei 500 Wegpunkten je Etage × 5 Etagen (wie 024, SC-002 mit Reserve).

**Constraints**: Read-only Berechnung; Lesen für alle angemeldeten Sitzungen, Schreiben nur MAP_MANAGE; keine Personendaten in Logs; deutsche UI-Texte.

**Scale/Scope**: Ein Eingang je Gebäude, einige hundert Räume.

## Constitution Check

| Principle / Rule | Status | Validation in this design |
|---|---|---|
| I. Test-First (non-negotiable) | PASS | `tasks.md` beginnt jede Geschichte mit fehlschlagenden Tests (Schrittverdichtung, Eindeutigkeit, Erdgeschoss-Regel, Fehlergründe, Textbildung) |
| II. Typed, consistent code | PASS | Controller → Service → reine Logikklasse; Records/DTOs; strikt typisiertes TS mit zod |
| III. Contract-first API | PASS | [contracts/directions-api.yaml](./contracts/directions-api.yaml) vor dem Code; bestehende Verträge unverändert |
| IV. Secure by default | PASS | READ/MAP_MANAGE über `RoleAccessFilter`; UUID-Parameter validiert; Positionen 0..1 geprüft; parametrisierte JPA-Queries; keine Personendaten in Logs |
| V. Simplicity & observability | PASS | Eine Tabelle, kein Cache, kein neuer Dienst; strukturierte Logzeile `directions_unavailable reason=…` |
| Stack constraints | PASS | Keine neue Abhängigkeit |

Post-design re-check: PASS.

## Entscheidungen (Details in `research.md`)

| # | Entscheidung | Kern |
|---|---|---|
| D1 | Eine Tabelle `building_entrance` (Position + optionale Anbindung) | höchstens ein Eingang je Gebäude per `UNIQUE(building_id)`; einfacher als 027 mit zwei Tabellen |
| D2 | Eingang nur auf Karte der untersten Etage | Service-Regel `floor.position == 0`, sonst 409 |
| D3 | Route = bestehende Dijkstra-Bausteine von 024 | gleiche Meter/Sekunden; Start = Wegpunkt des Eingangs |
| D4 | Antwort strukturiert, Text im Frontend | UI-Texte bleiben an einer Stelle (Deutsch), testbar ohne Backend |
| D5 | „Nicht verfügbar“ ist 200 mit Grund | wie `neighbors` in 024; UI zeigt Grund statt Fehler |
| D6 | Richtung aus Abbiegewinkel: ±30° = geradeaus | Wegpunkte auf gerader Linie werden zu einem Schritt zusammengefasst |
| D7 | Eingang liegt in eigener Kartenebene und eigenem Panel | Karteneditor-Bestand unberührt (Muster `FloorDisplayLayer`) |

## Project Structure

### Documentation (this feature)

```text
specs/028-entrance-room-directions/
├── plan.md  research.md  data-model.md  quickstart.md
├── contracts/directions-api.yaml
├── checklists/requirements.md
└── tasks.md              # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/
├── resources/db/migration/V24__building_entrance.sql
└── java/at/mci/igp/raumlotse/
    ├── domain/BuildingEntrance.java
    ├── repository/BuildingEntranceRepository.java
    ├── service/BuildingEntranceService.java      # Setzen/Verschieben/Entfernen, Anbindung, Regeln (Erdgeschoss, eindeutig)
    ├── service/EntranceDirectionsBuilder.java    # rein: Pfad -> Schritte (Abbiegewinkel, Zusammenfassen, Türseite)
    ├── service/DirectionsService.java            # Graph, Eingang des Raumgebäudes, Gründe, Aufruf Builder
    ├── controller/BuildingEntranceController.java# /api/maps/{mapId}/entrance (+ path-attachment)
    ├── controller/DirectionsController.java      # GET /api/rooms/{roomId}/directions
    ├── dto/{EntranceResponse,EntrancePositionRequest,DirectionsResponse,DirectionStepResponse}.java
    └── service/RoleAccessFilter.java             # neue Regeln (READ / MAP_MANAGE)
backend/src/test/…                                # je Klasse test-first; AuthorizationMatrixTest erweitert

frontend/src/
├── API/directions.ts ; API/entrance.ts ; types/directions.ts (zod)
├── components/Directions/{RoomDirections.tsx,.css,directionText.ts,useRoomDirections.ts}
├── components/FloorMap/EntranceLayer.tsx(+css)   # Markierung, zuschaltbar, eigenes Symbol
├── components/PathNetwork/EntrancePanel.tsx      # setzen, anbinden, Status „nicht angebunden“
└── pages/RoomDetailPage.tsx, MapPage.tsx         # nur ergänzend: Abschnitt bzw. Ebene + Panel
```

**Structure Decision**: Bestehendes Backend-/Frontend-Layout; nichts Neues auf oberster Ebene.

## Delivery order (maps to tasks)

1. Migration V24 + Bestandsschutz-Test → 2. Eingang-API und Regeln (US2, Backend) → 3. Kartenebene und Panel (US2, Frontend) → 4. `EntranceDirectionsBuilder` + `DirectionsService` + Endpunkt (US1) → 5. Raumansicht-Abschnitt und Textbildung (US1) → 6. Option barrierefrei (US3) → 7. Doku/Hilfetext und Gesamtlauf.

## Complexity Tracking

Keine Verstöße; keine zusätzliche Komplexität über das Bestehende hinaus.
