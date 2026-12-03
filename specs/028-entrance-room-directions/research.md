# Research: Wegbeschreibung vom Gebäudeeingang zum Raum

Keine offenen NEEDS CLARIFICATION. Befunde aus dem Bestand und daraus abgeleitete Entscheidungen.

## R1 – Wo lebt der Eingang?
- **Befund**: 027 modelliert Etagen-Displays mit Platzierungs- und Anbindungstabelle. Der Eingang ist je Gebäude einmalig und ohne Token/Name.
- **Decision**: Eine Tabelle `building_entrance(building_id UNIQUE, map_id, x, y, waypoint_id NULL)`. Anbindung = `waypoint_id` mit zusammengesetztem FK `(waypoint_id, map_id)` → `path_waypoint(id, map_id)`.
- **Rationale**: Eindeutigkeit je Gebäude als DB-Constraint, weniger Tabellen, eine Zeile = ein Eingang.
- **Alternatives**: Zwei Tabellen wie 027 (unnötig, da kein getrennter Lebenszyklus); Spalte an `building`/`floor` (ändert Bestandstabellen, Bestandsschutz).

## R2 – Erdgeschoss
- **Befund**: 024 hat `floor.position`; 0 = Erdgeschoss, `ground_floor` ist abgeleitet.
- **Decision**: Service prüft `position == 0` der Etage der Karte; sonst 409 `ENTRANCE_NOT_GROUND_FLOOR`. Verschiebt ein Administrator später die Etagenreihenfolge, bleibt der Eingang bestehen, wird aber im Panel als „nicht im Erdgeschoss“ gewarnt und die Beschreibung meldet `NO_ENTRANCE`.
- **Alternatives**: Eingang bei Umordnung löschen (überraschender Datenverlust).

## R3 – Routenberechnung
- **Decision**: `RoutingGraph.build(network, mapInfos, accessibleOnly)` + `RouteCalculator.shortest(graph, entranceWaypoint, roomWaypoint)`; Meter/Sekunden wie `RouteFinder.toRoute` (Rundung identisch). Gründe werden wie in `RouteFinder` ermittelt (SCALE_MISSING, NOT_CONNECTED, NO_ACCESSIBLE_ROUTE), plus `NO_ENTRANCE`, `ENTRANCE_NOT_ATTACHED`.
- **Rationale**: Parität zu 024 (SC/FR-009), kein zweiter Algorithmus.
- **Alternatives**: `RouteFinder` erweitern (würde 024 verändern); Eingang als Pseudo-Raum eintragen (Bestandsdaten verändert).

## R4 – Gebäude des Raumes
- **Decision**: Gebäude über die Karte der Raumplatzierung (`RoomPlacement → FloorMap → Floor → Building`). Raum ohne Platzierung → `ROOM_NOT_ATTACHED`.
- **Rationale**: Es gibt keinen anderen Gebäudebezug (Räume sind über Platzierungen verortet).

## R5 – Schrittverdichtung und Richtung
- **Decision**: Pfad (Wegpunktfolge je Etage, in Pixel unter Berücksichtigung von Breite/Höhe, wie `PathGeometry`) wird in Teilstrecken zerlegt; Folgesegmente mit Abbiegewinkel < 30° werden zusammengefasst. Abbiegung ≥ 30°: LEFT/RIGHT (Vorzeichen des Kreuzprodukts, y-Achse nach unten beachtet). Erster Schritt hat keine Richtung (`STRAIGHT`, „vom Eingang aus“). Stockwerkswechsel = eigener Schritt (Art, Quell-/Zielstockwerk); nach dem Wechsel startet die Blickrichtung neu (erster Schritt wieder `STRAIGHT`).
- **Türseite**: Kreuzprodukt aus letzter Laufrichtung und Vektor Wegpunkt → Raummarkierung; Betrag unter Schwelle ⇒ `null` (nicht ermittelbar, Spec US1-4 „sofern ermittelbar“).
- **Alternatives**: Himmelsrichtungen (Karten sind nicht genordet); 8 Sektoren (zu fein für Fließtext).

## R6 – Text im Frontend
- **Decision**: Backend liefert Typ/Richtung/Meter/Etagennamen; `directionText.ts` bildet deutsche Sätze („Gehen Sie 25 m geradeaus.“, „Biegen Sie links ab und gehen Sie 12 m.“, „Nehmen Sie den Aufzug in den 2. Stock.“, „Der Raum liegt rechts.“) und die Stichwortform (kurz: „25 m geradeaus“). Beide Darstellungen werden aus denselben Daten erzeugt; Standard: Sätze, kompakt als Liste.
- **Rationale**: Alle UI-Texte an einer Stelle, ohne Backend-Locale; Spec fordert „natürliche Sprache oder Stichworte“.

## R7 – Zeit
- **Decision**: Gesamtzeit = `walkingSeconds` der Route (Gehgeschwindigkeit 1,2 m/s, Stockwerkskosten 15 s/30 s aus 024); Anzeige auf ganze Minuten aufgerundet, min. „unter 1 Minute“.

## R8 – Migration
- **Befund**: letzte Migration `V23__floor_displays.sql`. 
- **Decision**: `V24__building_entrance.sql`, nur `CREATE`. Falls ein anderer Feature-Zweig zuvor V24 belegt, vor dem Merge umnummerieren.
