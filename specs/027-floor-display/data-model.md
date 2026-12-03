# Data Model: Etagen-Display

Migration `V23__floor_displays.sql` (V21 = 022, V22 = 026). **Nur `CREATE TABLE` / `CREATE INDEX`; keine Änderung an Bestandstabellen oder -daten.** IDs UUID, Koordinaten `NUMERIC(6,5)` als Anteile (0..1) der Karte wie bei `room_placement` und `path_waypoint`. Fremdschlüssel zeigen nur von neuen auf alte Tabellen.

## floor_display
| Column | Type | Notes |
|---|---|---|
| id | UUID PK | |
| floor_id | UUID NOT NULL → floor(id) ON DELETE CASCADE | Etage (Haus + Stockwerk) |
| name | VARCHAR(80) NOT NULL | z. B. „Aufzugsflur“; eindeutig je Etage (`UNIQUE (floor_id, lower(name))` als Index) |
| created_at | TIMESTAMPTZ NOT NULL | |
| | UNIQUE (id, floor_id) | Ziel eines zusammengesetzten Fremdschlüssels (optional, falls benötigt) |

Index auf `floor_id`.

## floor_display_token
| Column | Type | Notes |
|---|---|---|
| id | UUID PK | |
| floor_display_id | UUID NOT NULL → floor_display(id) ON DELETE CASCADE | |
| token_hash | CHAR(64) NOT NULL UNIQUE | SHA-256 des Secrets (nie Klartext) |
| created_at, created_by, revoked_at, last_used_at | wie `display_token` | |

Partieller Unique-Index: höchstens ein aktiver Token je Display (`WHERE revoked_at IS NULL`).

## floor_display_placement
| Column | Type | Notes |
|---|---|---|
| floor_display_id | UUID PK → floor_display(id) ON DELETE CASCADE | höchstens eine Platzierung je Display |
| map_id | UUID NOT NULL → floor_map(id) ON DELETE CASCADE | Kartenlöschung entfernt nur diese Zeile; das Display bleibt „unplatziert“ (FR-042) |
| x, y | NUMERIC(6,5) NOT NULL | CHECK 0..1 |
| | UNIQUE (floor_display_id, map_id) | Ziel für die Anbindung |

Service-Regel (nicht per DB erzwingbar): die Karte muss zur Etage des Displays gehören (`floor_map.floor_id = floor_display.floor_id`), sonst 409/422.

## floor_display_path_attachment
| Column | Type | Notes |
|---|---|---|
| floor_display_id | UUID PK | höchstens eine Anbindung je Display |
| map_id | UUID NOT NULL | |
| waypoint_id | UUID NOT NULL | |
| | FK (floor_display_id, map_id) → floor_display_placement(floor_display_id, map_id) ON DELETE CASCADE | nur platzierte Displays; Entfernen der Platzierung löst die Anbindung |
| | FK (waypoint_id, map_id) → path_waypoint(id, map_id) ON DELETE CASCADE | gleiche Karte; Löschen des Wegpunkts löst nur die Anbindung |

(`path_waypoint` hat bereits `UNIQUE (id, map_id)` aus V19.)

## Lebenszyklus / Kaskaden
- Display löschen → Token, Platzierung, Anbindung kaskadieren; Bestandsdaten unberührt.
- Platzierung entfernen/verschieben → Anbindung bei Entfernen weg; Verschieben ändert nur x/y (Anbindung bleibt, Blickrichtung ändert sich).
- Wegpunkt gelöscht → nur Anbindung weg. Karte gelöscht → Platzierung (+Anbindung) weg, Display + Token bleiben. Etage gelöscht → Displays weg.
- Segment teilen (bestehende Funktion) → Anbindungen auf Wegpunkten bleiben gültig, da Wegpunkte erhalten bleiben.

## Abgeleitet (nicht gespeichert)
- **Wegstatus** je Display: `OK`, `NOT_PLACED`, `NOT_ATTACHED`, `NO_ORIENTATION`, `SCALE_MISSING`.
- **Wegangabe** je Raum (Feed): `direction` (8 Werte), `meters` (0,1), `seconds`; oder `reason` ∈ `ROOM_NOT_ATTACHED`, `UNREACHABLE` (anderer Netzteil), plus Display-Grund wie oben.
- **Etagen-Räume**: aktive Räume der Etage (`room.floor_id`), nach Name natürlich sortiert; Raum ohne Platzierung/Anbindung bleibt in der Liste (ohne Weg).

## Feed (Schnappschuss, vgl. contracts)
`FloorDisplayFeed { building, floor, generatedAt, display {name, pathStatus}, rooms[ {roomId, name, status, current{title|null,start,end}|null, next{title|null,start,end}|null, route{direction, meters, seconds}|null, routeReason|null} ] }` – ohne Personen-, Notiz- oder Geräte-Felder.

## Zustandsübergänge Token
`none → active (Anlage)` → `active → active' (Rotation: alter revoked, neuer aktiv)` → `active → revoked`. Anzeige: 401 bei `revoked`/unbekannt.
