# Quickstart: Spontanbuchung mit direktem Check-in

## Voraussetzungen
Stack läuft (`docker compose up`), Raum mit Sitzordnung, angemeldete Person mit Recht RESERVE; Check-in-Fenster laut Admin-Einstellung (Standard 10 Min. vorher).

## Automatisierte Tests
- Backend: `cd backend && ./mvnw test -Dtest='SpontaneousBookingCalculatorTest,CheckInServiceTest,ReservationControllerTest,CheckInControllerTest'`
- Frontend: `cd frontend && npx vitest run src/pages/CheckInPage.test.tsx src/pages/RoomDetailPage.test.tsx src/components/DirectCheckInPrompt`

## Manuelle Szenarien
1. **Frei**: `/rooms/<id>/check-in?method=qr` bei freiem Raum, keine eigene Buchung → „Der Raum ist frei“, „Jetzt buchen“. Link führt zu `/rooms/<id>?start=…&end=…&via=qr`; Beginn = nächste volle Minute, Ende +60 Min.
2. **Begrenzt**: Fremde Buchung in 30 Min. → Ende = deren Beginn.
3. **Belegt**: Laufende Buchung anderer Person → „Belegt bis HH:MM“, kein „Jetzt buchen“, kein Name.
4. **Zu früh/abgelaufen**: Eigene spätere bzw. abgelaufene Buchung, Raum frei → Meldung und „Jetzt buchen“.
5. **Direkter Check-in**: Buchen mit Beginn in nächster Minute → Fokus auf „Direkt einchecken?“; „Jetzt einchecken“ → Buchung ACTIVE, Geräte-Ergebnis; `check_in_method = QR` (bei `via=qr`) sonst `MANUAL`.
6. **Außerhalb Fenster**: Beginn in 2 Std. → keine Frage, Text „Check-in ab HH:MM möglich“.
7. **Link-Vorschau**: Aufruf der Check-in-Seite ändert keine Buchung.
