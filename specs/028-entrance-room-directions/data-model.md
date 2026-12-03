# Data Model: Wegbeschreibung vom Gebäudeeingang

Migration `V24__building_entrance.sql`: **nur `CREATE TABLE`/`CREATE INDEX`**, keine Änderung an Bestandstabellen oder -daten. Koordinaten `NUMERIC(6,5)` als Anteile (0..1) wie `room_placement`.

## building_entrance
| Column | Type | Notes |
|---|---|---|
| id | UUID PK | |
| building_id | UUID NOT NULL UNIQUE → building(id) ON DELETE CASCADE | höchstens ein Eingang je Gebäude |
| map_id | UUID NOT NULL → floor_map(id) ON DELETE CASCADE | Karte des Erdgeschosses desselben Gebäudes |
| x, y | NUMERIC(6,5) NOT NULL | CHECK 0..1 |
| waypoint_id | UUID NULL | Anbindung an das Wegenetz |
| created_at | TIMESTAMPTZ NOT NULL | |
| | UNIQUE (id, map_id) | optional für Folge-FKs |
| | FK (waypoint_id, map_id) → path_waypoint(id, map_id) ON DELETE SET NULL (waypoint_id) | Löschen des Wegpunkts löst nur die Anbindung (Spaltenliste, ab PostgreSQL 15; Projekt nutzt 17) |

Index auf `map_id`.

Service-Regeln (nicht per DB erzwingbar): Karte gehört zu einer Etage dieses Gebäudes und diese Etage hat `position = 0`; sonst 409.

**Kaskaden**: Kartenlöschung und Gebäudelöschung entfernen die Eingangszeile. Wegpunktlöschung setzt nur `waypoint_id` auf NULL; der Eingang bleibt als „nicht angebunden“ bestehen.

## Abgeleitet (pro Anfrage, nicht gespeichert)

### Directions
| Field | Notes |
|---|---|
| roomId, accessibleOnly | Echo |
| available | false ⇒ `reason` gesetzt, `steps` leer, keine Zeit/Strecke |
| reason | `NO_ENTRANCE`, `ENTRANCE_NOT_ATTACHED`, `ROOM_NOT_ATTACHED`, `SCALE_MISSING`, `NOT_CONNECTED`, `NO_ACCESSIBLE_ROUTE` |
| distanceMeters, walkingSeconds | identisch zur Route nach 024 |
| steps[] | geordnet |

### Step
| Field | Notes |
|---|---|
| type | `WALK`, `FLOOR_CHANGE`, `ARRIVE` |
| direction | WALK: `STRAIGHT`, `LEFT`, `RIGHT` (Richtung der Abbiegung vor dieser Teilstrecke) |
| meters | WALK |
| floorName | Etage, auf der der Schritt stattfindet |
| connectionType, connectionName, targetFloorName | FLOOR_CHANGE |
| roomName, doorSide | ARRIVE; `doorSide` ∈ `LEFT`, `RIGHT`, `null` |

## Regeln
- Höchstens ein Eingang je Gebäude; Setzen auf demselben Gebäude und gleicher Karte verschiebt, auf anderer Karte 409.
- Eingang ohne Anbindung ⇒ `ENTRANCE_NOT_ATTACHED`.
- Raum im Erdgeschoss mit Wegpunkt = Eingangs-Wegpunkt: ein `ARRIVE`-Schritt, Strecke 0.
- Es werden keine Eingänge anderer Gebäude verwendet.
