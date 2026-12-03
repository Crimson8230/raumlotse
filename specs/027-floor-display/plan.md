# Implementation Plan: Etagen-Display (Floor Display)

**Branch**: `027-floor-display` (von `026-trmnl-display-token`) | **Date**: 2026-12-03 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification `specs/027-floor-display/spec.md`; baut auf 012 (Karten, Platzierung), 022 (Veranstaltungstitel), 023 (Wegenetz), 024 (Routing, Richtung) und 026 (Display-Token, Guard, Türschild-Komponenten) auf.

## Summary

Ein **Etagen-Display** ist eine neue Entität (Name, Etage), die einen eigenen Token (nur Hash) trägt, optional als eigene Markierung auf der Karte der Etage platziert und wie ein Raum an einen Wegpunkt des Wegenetzes angebunden wird. Ein öffentlicher, token-geschützter, nur lesender Feed liefert für die Etage des Displays alle aktiven Räume mit Zustand, laufendem und nächstem Veranstaltungstitel (022) und der **Wegangabe** (Richtung in acht Sektoren, Meter, Laufzeit) vom Standort des Displays. Die Wegangabe verwendet Graph, Dijkstra-Baum, Gehgeschwindigkeit und Rundung der bestehenden Routenberechnung (024); nur die Richtungsklassifizierung (acht statt drei Sektoren) ist neu. Eine neue Seite `/display/floor#token=…` zeigt den Feed nach dem Board „Etagenanzeige“ (Farbe aus Design-Tokens, Uhr, Datum, Stand, Jetzt-Marke), teilt die Räume nach Bildschirmhöhe in Seiten, wechselt sie im Kreis und aktualisiert jede Minute, ohne die Seite zurückzusetzen.

**Bestandsschutz** (Vorgabe): Die Migration `V23` legt ausschließlich neue Tabellen an (kein `ALTER` bestehender Tabellen, keine Datenänderung); bestehende Antwortformen (`NetworkWideResponse`, `MapNetworkResponse`, `PathIssuesResponse`, Platzierungen) bleiben **unverändert**; Displays haben eigene Endpunkte, eigene Tabellen und eine eigene, zuschaltbare Kartenebene. Siehe Abschnitt „Bestandsschutz-Strategie“.

## Technical Context

**Language/Version**: Java 21 / Spring Boot; TypeScript (strict) / React 19, Vite; keine neue Laufzeit.

**Primary Dependencies**: Nur Bestehendes (Spring Web/Security/JPA, Flyway, zod, Vitest/RTL, axe, Testcontainers). **Keine neue Bibliothek.**

**Storage**: PostgreSQL 17. `V23__floor_displays.sql` legt `floor_display`, `floor_display_token`, `floor_display_placement`, `floor_display_path_attachment` an (nur `CREATE`). V21 = 022, V22 = 026; der zurückgestellte Stand von 025 (ebenfalls V21) bleibt unberührt.

**Testing**: Backend: Unit (Richtungssektoren, Wegangabe-Parität zu 024), MockMvc/Testcontainers (Token-Lebenszyklus, Hash-only, Etagen-Isolation, einheitliches 401, Rate-Limit, Autorisierungsmatrix, Platzierung/Anbindung, Lebenszyklus-Kaskaden), **Bestandsschutz-Tests** (Migration von V22 auf V23 mit Seed-Daten; Schnappschuss-Vergleich aller Kartentabellen vor/nach Display-Operationen). Frontend: Vitest/RTL (Paging, natürliche Sortierung, Richtungs-/Wegzeile, Fehlerzustände, reduzierte Bewegung, kein Tokenleck), axe, `pages.rules.test.ts` (keine rohen Farbwerte), Kartenebene und Admin-Seite.

**Target Platform**: Docker Compose (unverändert); Frontend statisch auf S3, API unter `/api/*` hinter CloudFront; Kiosk-Browser (Monitor/Tablet).

**Project Type**: Full-stack-Webanwendung (kein neuer Dienst).

**Performance Goals**: Feed für Etage mit bis zu 40 Räumen in < 300 ms (ein Graph-Aufbau, ein Dijkstra-Baum pro Display); Anzeige bleibt bei 40 Zeilen flüssig.

**Constraints**: Keine Personendaten im Feed; Hash-only Secrets; konstantes 401 für fehlend/ungültig/widerrufen/rotiert; Rate-Limit über `DisplayRequestGuard`; Token nur im URL-Fragment und im Header `Authorization`, nie in Logs; Zeiten Europe/Berlin; Änderung ausschließlich additiv für Kartendaten (FR-040…044).

**Scale/Scope**: Dutzende Räume je Etage, wenige Displays je Etage.

## Constitution Check

| Principle / Rule | Status | Validation in this design |
|---|---|---|
| I. Test-First (non-negotiable) | PASS | `tasks.md` stellt je Geschichte zuerst fehlschlagende Tests (inkl. Bestandsschutz-Tests vor jeder Migration/Schreib-API) |
| II. Typed, consistent code | PASS | Java-Records/DTOs, strikt typisierter Feed in TS mit zod-Schema; ESLint/tsc grün als Gate |
| III. Contract-first API | PASS | `contracts/floor-display-api.yaml` definiert Feed, Verwaltung, Karten-Endpunkte vor dem Code; bestehende Verträge unverändert |
| IV. Secure and data-respecting | PASS | Hash-only, Etagen-Scope, einheitliches 401, Rate-Limit, kein Personenbezug, Fragment statt Query; neuer öffentlicher Pfad `GET /api/floor-display` steht in `AuthorizationMatrixTest`; Parametrisierte Queries (JPA) |
| V. Simplicity and observability | PASS | Keine neue Bibliothek, kein neuer Dienst; Wiederverwendung von Token-Hash, Guard, Graph, Dijkstra-Baum; strukturierte Logzeilen (ohne Secrets) für Anlage/Rotation/Widerruf/Platzierung |
| Stack constraints | PASS | Keine Abhängigkeit hinzugefügt |
| Workflow | PASS (Hinweis) | Branch zweigt von `026-…` ab (nicht von `dev`), Kette wird am Ende gemeinsam als PR-Kette gepusht; nicht pushen |

**Post-design re-check**: PASS (siehe Abschnitt Bestandsschutz-Strategie; kein neuer Verstoß).

## Entscheidungen (Kurzfassung, Details in `research.md`)

| # | Entscheidung | Kern |
|---|---|---|
| D1 | Token gehört zum **Display**, nicht zur Etage | Standort ⇒ Richtungen; eigene Tabelle `floor_display_token`, damit Raum-Token und Etagen-Token einander nie freigeben |
| D2 | Eigene Tabellen/Endpunkte, **kein** Eingriff in bestehende DTOs | Bestandsschutz; Prüfliste für Displays liefert der neue Karten-Display-Endpunkt, `PathIssuesResponse` bleibt unverändert |
| D3 | Wegangabe = bestehende Bausteine (`RoutingGraph`, `RouteCalculator.tree`, `RoutingDefaults`) + neuer `FloorDisplayWayfinder` | gleiche Meter/Sekunden wie 024 (SC-010); nur 8-Sektoren-Klassifizierung neu |
| D4 | Blickrichtung wie bei Räumen | Person steht am Anbindungspunkt und blickt zur Display-Markierung |
| D5 | Seitenaufteilung im Browser | Server liefert alle Räume sortiert; Seitengröße aus Höhe/Zeilenhöhe per `ResizeObserver` |
| D6 | Neuer Hook `useFloorDisplayFeed` statt Änderung von `useDoorSignFeed` | anderes Fehlerverhalten (401 ⇒ Daten verwerfen, Offline-Flag) ohne Regression des Türschilds |
| D7 | Admin-UI: neue Seite „Etagen-Displays“ + Kartenebene/Panel im Karteneditor | Anlage/Token dort; Platzieren/Anbinden auf der Karte, wo Räume schon platziert werden |
| D8 | Kein QR-Code | Board sieht keinen vor |

## Bestandsschutz-Strategie (Karten, Markierungen, Wege)

1. **Migration rein additiv**: `V23` enthält nur `CREATE TABLE`/`CREATE INDEX`; keine `ALTER`, `UPDATE`, `DELETE` auf Bestandstabellen. Fremdschlüssel zeigen von den neuen auf die alten Tabellen (nie umgekehrt), `ON DELETE CASCADE` wirkt nur auf neue Zeilen.
2. **Keine Änderung bestehender Verträge**: `NetworkWideResponse`, `MapNetworkResponse`, `PathIssuesResponse`, `MapDetailResponse`, Platzierungs-Endpunkte unverändert; `RoutingGraph.build` und `NeighborCalculator` werden nur gelesen/aufgerufen, nicht verändert (Wiederverwendung statt Anpassung).
3. **Eigene Schreibwege**: Display-Platzierung/-Anbindung über eigene Endpunkte (`/api/maps/{mapId}/floor-displays/…`); der Karteneditor speichert weiterhin pro Aktion (kein Sammel-Speichern), also überschreiben sich Datenarten nicht (FR-043).
4. **Einzige Berührung des Wegenetzes**: Das Anbinden „auf einem Weg“ nutzt den vorhandenen Teilen-Endpunkt (`/segments/{id}/split`) wie bei Räumen und danach die Display-Anbindung an den neuen Wegpunkt.
5. **Tests**: (a) `FloorDisplayMigrationTest`: Flyway auf V22, Seed mit Karten/Platzierungen/Verbindungen/Wegpunkten/Wegen/Maßstab/Anbindungen, Migration auf V23, Zeilenanzahl und Inhalt aller Bestandstabellen identisch; (b) `FloorDisplayMapIsolationIntegrationTest`: Schnappschuss (Anzahl + Hash der Zeilen) der Bestandstabellen vor/nach Anlegen, Platzieren, Verschieben, Anbinden, Entfernen, Löschen von Displays und nach Löschen von Karte/Wegpunkt/Raum (nur Display-Zeilen ändern sich); (c) Frontend: bestehende `PathOverlay`-/`MapCanvas`-/`ConnectionLayer`-Tests bleiben unverändert grün.
6. **Betrieb**: Doku empfiehlt vor dem Update eine Datenbanksicherung (`pg_dump`); Rollback = Anwendung zurück auf V22-Stand, die vier neuen Tabellen bleiben ungenutzt (Bestandsdaten unberührt, FR-044).

## Project Structure

### Documentation (this feature)

```text
specs/027-floor-display/
├── plan.md  research.md  data-model.md  quickstart.md
├── contracts/floor-display-api.yaml
├── contracts/floor-display-layout.md
├── checklists/requirements.md
└── tasks.md              # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/
├── resources/db/migration/V23__floor_displays.sql
└── java/at/mci/igp/raumlotse/
    ├── domain/{FloorDisplay,FloorDisplayToken,FloorDisplayPlacement,FloorDisplayPathAttachment}.java
    ├── repository/{FloorDisplayRepository,FloorDisplayTokenRepository,FloorDisplayPlacementRepository,FloorDisplayPathAttachmentRepository}.java
    ├── service/FloorDisplayTokenService.java      # nutzt DisplayTokenService.hash/newSecret (kleine Sichtbarkeitsänderung, kein Verhaltenswechsel)
    ├── service/FloorDisplayService.java           # CRUD, Platzierung, Anbindung, Status/Gründe
    ├── service/FloorDisplayFeedService.java       # Feed: Räume, Titel (022), Wegangaben
    ├── service/FloorDisplayWayfinder.java         # 8-Sektoren-Richtung + Meter/Sekunden (RoutingGraph/RouteCalculator)
    ├── controller/FloorDisplayController.java     # GET /api/floor-display (Bearer), DisplayRequestGuard
    ├── controller/FloorDisplayAdminController.java# /api/admin/floors/{id}/displays, /api/admin/floor-displays/{id}/token
    ├── controller/FloorDisplayMapController.java  # /api/maps/{mapId}/floor-displays (+ placement, path-attachment)
    ├── dto/FloorDisplayFeedResponse, FloorDisplayResponse, FloorDisplayTokenResponse, FloorDisplayRequest, Placement/Attachment DTOs
    ├── service/RoleAccessFilter.java              # neue Regeln (ADMIN / MAP_MANAGE / READ)
    └── config/SecurityConfig.java                 # permitAll für GET /api/floor-display
backend/src/test/…                                  # je Klasse test-first; AuthorizationMatrixTest erweitert

frontend/src/
├── API/{floorDisplay,floorDisplayAdmin}.ts ; types/floorDisplay.ts (zod)
├── components/FloorDisplay/{FloorDisplay.tsx,FloorDisplay.css,floorDisplayLogic.ts,useFloorDisplayFeed.ts}
├── components/FloorMap/FloorDisplayLayer.tsx(+css)  # Markierung, zuschaltbar, eigenes Symbol
├── components/PathNetwork/DisplayAttachmentPanel.tsx
├── components/FloorDisplayTokenPanel/…             # nach Vorbild RoomDisplayTokenPanel
├── pages/FloorDisplayPage.tsx (route /display/floor)
├── pages/FloorDisplaysAdminPage.tsx (route /admin/floor-displays)
└── App.tsx, MapPage.tsx (nur ergänzend: Ebene + Panel), Navigation (Link)

docs/ETAGENDISPLAY-EINRICHTUNG.md ; docs/UEBERGABE-COMPOSE-TRMNL.md (Fehlerseiten-Regel /display/floor; sonst „keine Änderung“)
```

**Structure Decision**: Bestehendes Backend-/Frontend-Layout; nichts Neues auf oberster Ebene, keine Änderung an Compose/AWS (CloudFront: `/display/floor` ist eine App-Route wie `/display/sign`, `/api/floor-display` liegt unter `/api/*`, Header `Authorization` wird bereits weitergereicht).

## Delivery order (maps to tasks)

1. Migration V23 + Bestandsschutz-Tests (Red/Green) → 2. Display-Entität + Token-Lebenszyklus + Admin-API (US6) → 3. Platzierung + Anbindung (Karten-API, Kartenebene, Panel) (US4) → 4. `FloorDisplayWayfinder` + Feed (US1, US3) → 5. Seite: Layout, Paging, Aktualisierung, Fehlerzustände (US1, US2, US5, US7) → 6. Admin-Seite „Etagen-Displays“ → 7. Doku + Gesamtlauf (US8).

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| Vier neue Tabellen statt Erweiterung von `display_token`/`room_placement` | Bestandsschutz: kein `ALTER`, kein Eingriff in Platzierungs-Upsert und 026-Token-Constraints | Nullable-Spalten in `display_token`/`room_placement` würden Bestandsschema und Contracts verändern |
| Neuer `FloorDisplayWayfinder` | Acht Sektoren statt drei, alle Räume statt max. 3 je Seite | `NeighborCalculator` ändern würde 024 (Türschild) verändern |
| Eigener Feed-Hook | Anderes Fehlerverhalten (401 verwirft, Offline-Hinweis) | `useDoorSignFeed` ändern riskiert Regression von 026 |
