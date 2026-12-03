# Research: Spontanbuchung mit direktem Check-in

## R1 – Wo liegt „Raum jetzt frei“? (offener Punkt)
- **Decision**: Additiver Block `spontaneous` in `GET /api/rooms/{roomId}/check-in`.
- **Rationale**: Die Seite ruft diese Vorschau ohnehin auf; ein Request statt zwei, Authentifizierung und Raumprüfung (aktiv, 404) sind schon da, kein Race zwischen zwei Abfragen. Der Block ist für alle angemeldeten Personen gleich und enthält keine Personendaten.
- **Alternatives**: (a) `GET …/status` erweitern: dessen Antwort wird vom Raumdisplay/Geräten gepollt und kennt AVAILABLE/RESERVED/OCCUPIED, aber nicht den Vorschlag; Vermischung der Zwecke. (b) Neuer Endpunkt `…/availability`: zweiter Request und doppelte Absicherung ohne Mehrwert.

## R2 – Was bedeutet „frei“?
- **Decision**: `findCovering(roomId, now)` leer (gleiche Regel wie Raumstatus 014: ACTIVE ab Check-in, RESERVED ab Beginn). Zusätzlich `bookable`: nächste Buchung (RESERVED/ACTIVE, Beginn ≥ now) beginnt nicht vor oder zum Vorschlagsbeginn.
- **Rationale**: Konsistent zur Raumanzeige; „Beginn genau in der nächsten Minute“ → `bookable=false` ohne Sonderzweig im UI.
- **Alternatives**: Nur `findCovering` (liefert Buchung ab nächster Minute fälschlich als buchbar).

## R3 – Vorschlag
- **Decision**: `start = ceil_to_minute(now)` (liegt `now` genau auf der Minute: `now + 1 min`, da Server `start > now` verlangt); `end = min(start + 60 min, nächsterBeginn)`. Standarddauer als Konstante, nicht einstellbar.
- **Rationale**: Spezifikation FR-006/007; serverseitig, damit Client-Uhr keine Rolle spielt. Der Client reicht die Werte als ISO-Instants in `?start=&end=` weiter (Formular unterstützt das).
- **Alternatives**: Client-Berechnung (Uhrabweichung → „Beginn in der Vergangenheit“).

## R4 – Direkter Check-in nach Buchung
- **Decision**: Neuer lesender Endpunkt `GET /api/reservations/{id}/check-in-state` → `{canCheckInNow, opensAt, detail}`; Logik aus `activateReservation` in eine gemeinsame Methode extrahiert, damit Frage und Aktivierung nie auseinanderlaufen. „Jetzt einchecken“ → `POST /activate`.
- **Rationale**: Fenster (X Min. vorher, Kulanz, „Raum noch belegt“) ist serverseitig; Client darf es nicht nachbauen. Die In-App-Check-in-Logik (Gerätesteuerung `roomAutomation.prepare`) bleibt unverändert.
- **Alternatives**: Vorschau `GET …/check-in` wiederverwenden: wählt „die erste passende“ Buchung, nicht die neue.

## R5 – Check-in-Methode
- **Decision**: Kein neuer Wert. `activate` nimmt optional `{method: QR|NFC|MANUAL}`; ohne Body `MANUAL`. Der Client sendet QR/NFC nur, wenn er über den „Jetzt buchen“-Link der Check-in-Seite kam (`via`).
- **Rationale**: Beantwortet die Frage der Spezifikation (FR-012). `CheckInRequest` verbietet MANUAL für den Vor-Ort-Endpunkt; `activate` ist der In-App-Weg und darf alle drei Werte speichern, da Besitzer/Admin-Prüfung gleich bleibt.
- **Alternatives**: Neuer Wert `SPONTANEOUS` (Migration, Statistiken ändern sich) – verworfen.

## R6 – Fokus und Barrierefreiheit
- **Decision**: Komponente `DirectCheckInPrompt` mit `<section aria-labelledby>`, Überschrift „Direkt einchecken?“ mit `tabIndex=-1` und Fokus per Effekt nach erfolgreicher Buchung; Ergebnis `role=status`, Fehler `role=alert`; Buttons `min-height: 44px`.
- **Rationale**: FR-016; bestehende Muster in `CheckInPage`.

## R7 – Wechselzeit (Turnover)
- **Decision**: Vorschlag ignoriert die Wechselzeit (sie hängt von der noch nicht gewählten Sitzordnung ab); bei Konflikt greift die bestehende Prüfung beim Absenden.
- **Alternatives**: Wechselzeit im Vorschlag pauschal abziehen – würde Ende ohne Sitzordnung raten.
