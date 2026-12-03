# Quickstart: Etagen-Display validieren

Voraussetzungen: `docker compose up` (Backend, DB), `cd frontend && npm ci && npm run dev`; Testdaten mit einer Etage, Karte, Maßstab, Wegenetz und angebundenen Räumen (Features 012/023/024). Vor dem Test auf einer echten Datenbank: `pg_dump` sichern.

## 1. Bestandsschutz
1. Vor der Migration: Zeilenzahlen von `floor_map`, `room_placement`, `connection_point`, `path_waypoint`, `path_segment`, `map_reference_segment`, `room_path_attachment`, `connection_point_path_attachment` notieren (oder die automatischen Tests `FloorDisplayMigrationTest` / `FloorDisplayMapIsolationIntegrationTest` laufen lassen).
2. Backend starten (Migration V23). Zahlen erneut prüfen: unverändert; Karte, Marker, Wege im Karteneditor wie zuvor.

## 2. Display anlegen, platzieren, anbinden (Administrator)
1. Administration → „Etagen-Displays“ → Etage wählen → „Display anlegen“ (Name „Aufzugsflur“).
2. Karteneditor der Etage: Ebene „Displays“ einschalten, Display aus der Liste wählen, auf die Karte klicken (Markierung erscheint), „Anbinden“ und einen Wegpunkt klicken.
3. Erwartung: Status „Wegangaben möglich“; Raummarkierungen, Wege und Maßstab unverändert; Ebene lässt sich ausblenden.

## 3. Token und Adresse
1. Beim Display „Zugang erzeugen“: Adresse `…/display/floor#token=…` erscheint einmalig; danach nur Hinweis.
2. Adresse im Kiosk-Browser öffnen (optional `&interval=15`).

## 4. Anzeige prüfen
- Pro Raum: Pfeil + Wort + Meter + Laufzeit; Werte gegen `GET /api/routes?fromRoomId=…&toRoomId=…` (024; Parameternamen am Controller prüfen) für zwei Räume stichprobenartig vergleichen (gleiche Meter/Sekunden).
- Etage mit mehr Zeilen als Platz: „Seite 1 von n“, Wechsel im Kreis, Fensterhöhe ändern ⇒ Seiten werden neu geteilt.
- Reservierung ändern ⇒ nach ≤ 60 s sichtbar, Seite springt nicht zurück.
- Backend stoppen ⇒ Daten bleiben, „Verbindung unterbrochen“; wieder starten ⇒ Hinweis verschwindet.
- Token widerrufen ⇒ nach ≤ 60 s „Nicht berechtigt“, Daten weg; neuen Token einsetzen ⇒ läuft wieder.
- Betriebssystem „Bewegung reduzieren“ ⇒ harter Seitenwechsel.
- Token einer anderen Etage/eines Raums gegen `/api/floor-display` ⇒ identisches 401.

## 5. Automatische Prüfungen
`cd backend && ./mvnw test` · `cd frontend && npm run lint && npx tsc -b && npm test`.
