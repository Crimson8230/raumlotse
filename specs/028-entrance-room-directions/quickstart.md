# Quickstart: Wegbeschreibung vom Gebäudeeingang

## Voraussetzungen
- Lokale Umgebung wie in `README.md` (`docker compose up`), Migration V24 läuft beim Start.
- Ein Gebäude mit mindestens zwei Etagen, Karten mit Maßstab, Wegenetz, platzierten und angebundenen Räumen sowie einer angebundenen Treppe/einem Aufzug (Features 012, 023).

## Tests
- Backend: `cd backend && ./mvnw test -Dtest='BuildingEntrance*,Directions*,EntranceDirections*'`
- Frontend: `cd frontend && npm test -- Directions Entrance && npx tsc -b && npm run lint`

## Manuelle Validierung
1. **Eingang setzen (US2)**: Als Administrator `/map` öffnen, Erdgeschoss-Karte wählen, Ebene „Eingang“ einschalten, Eingang setzen und an einen Wegpunkt anbinden. Erwartung: eigenes Symbol, Status „angebunden“. Zweiten Eingang setzen ⇒ vorhandener wird verschoben; auf Obergeschoss-Karte ⇒ Ablehnung.
2. **Beschreibung (US1)**: Raum im Erdgeschoss öffnen ⇒ Abschnitt „Weg vom Eingang“ mit Schritten, Strecke und Minuten. Raum im Obergeschoss ⇒ zusätzlicher Schritt „Treppe/Aufzug in …“. Letzter Schritt nennt den Raum und, wenn ermittelbar, die Türseite.
3. **Paritätsprüfung**: `GET /api/routes?fromRoomId=<Raum am Eingang>&toRoomId=<Raum>` liefert dieselbe Strecke/Zeit wie `GET /api/rooms/<id>/directions`, sofern der Eingang am selben Wegpunkt wie der Startraum liegt.
4. **Barrierefrei (US3)**: Schalter aktivieren ⇒ nur Aufzugsschritte oder „kein barrierefreier Weg“.
5. **Fehlerfälle**: Eingang löschen / nicht anbinden / Maßstab entfernen ⇒ konkreter Grund statt Beschreibung, keine Zeitangabe.
6. **Bestandsschutz**: Nach den Schritten 1–5 sind Räume, Platzierungen, Wegpunkte und Anbindungen unverändert (Integrationstest `BuildingEntranceIsolationIntegrationTest`).

Verträge: [contracts/directions-api.yaml](./contracts/directions-api.yaml); Datenmodell: [data-model.md](./data-model.md).
