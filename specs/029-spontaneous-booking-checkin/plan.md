# Implementation Plan: Spontanbuchung per QR-Code/NFC mit direktem Check-in

**Branch**: `029-spontaneous-booking-checkin` | **Date**: 2026-12-03 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification `specs/029-spontaneous-booking-checkin/spec.md`; baut auf 014 (Check-in, Raumstatus, Fenster `CheckInWindow`) und dem vorhandenen Vorbelegen des Buchungsformulars über `?start=&end=` (008) auf.

## Summary

Die Vorschau `GET /api/rooms/{roomId}/check-in` wird **additiv** um einen Block `spontaneous` erweitert (frei/belegt bis, vorgeschlagener Beginn/Ende, `bookable`). Er enthält keine Personendaten und wird für jede Person berechnet, unabhängig von deren eigener Buchung. Die Check-in-Seite zeigt daraus „Der Raum ist frei“ + „Jetzt buchen“ bzw. „Belegt bis HH:MM“ und verlinkt auf die Raumseite mit `?start=…&end=…&via=qr|nfc` (Formular wird bereits darüber vorbelegt). Nach erfolgreicher Buchung fragt die Raumseite „Direkt einchecken?“. Ob das geht, liefert ein neuer, nur lesender Endpunkt `GET /api/reservations/{id}/check-in-state`, der dieselbe Fensterlogik wie `activateReservation` nutzt. „Jetzt einchecken“ ruft das vorhandene `POST /api/reservations/{id}/activate` auf, das einen optionalen Body `{method}` (QR/NFC/MANUAL) bekommt. Keine Migration, kein neuer Methodenwert, keine neue Bibliothek.

## Technical Context

**Language/Version**: Java 21 / Spring Boot; TypeScript (strict) / React, Vite

**Primary Dependencies**: Nur Bestehendes (Spring Web/JPA, zod falls schon genutzt, Vitest/RTL, axe, Testcontainers). Keine neue Bibliothek.

**Storage**: PostgreSQL 17, **keine Schemaänderung** (`check_in_method` kennt QR/NFC/MANUAL bereits).

**Testing**: Backend: Unit (`CheckInService`/Spontan-Berechnung mit fester `Clock`: frei, belegt, nächste Buchung genau zur nächsten Minute, fremde Belegung ohne Personendaten, Begrenzung auf nächste Buchung), MockMvc (Vorschau enthält Block; `check-in-state`; `activate` mit Methode, Rechte). Frontend: Vitest/RTL für Zustände frei/belegt/zu früh/abgelaufen, Link-Parameter, Frage nach Buchung (Fokus, Fenster ja/nein, Check-in-Ergebnis, Fehler), axe.

**Target Platform**: Docker Compose, Browser-SPA, mobil zuerst.

**Project Type**: Full-stack-Webanwendung.

**Performance Goals**: Zusätzliche Abfragen je Vorschau: eine (nächste Buchung); unkritisch.

**Constraints**: Beginn strikt in der Zukunft (Server-Regel unverändert); keine Personendaten im Status; Öffnen der Seite löst nichts aus; Check-in nur Buchender/Admin.

**Scale/Scope**: Eine Seite, eine Raumseite-Erweiterung, zwei Endpunkte (1 neu, 2 erweitert).

## Constitution Check

| Principle / Rule | Status | Validation in this design |
|---|---|---|
| I. Test-First | PASS | `tasks.md` beginnt jede Story mit fehlschlagenden Tests (Backend + Vitest) |
| II. Typed, consistent code | PASS | Records/DTOs, Controller → Service; TS strict |
| III. Contract-first API | PASS | [contracts/spontaneous-booking-api.yaml](./contracts/spontaneous-booking-api.yaml); alle Änderungen additiv/abwärtskompatibel |
| IV. Secure by default | PASS | Nur Buchende/Admin dürfen `check-in-state` und `activate`; Statusblock ohne Personendaten; Methodenwert per Enum validiert; keine Personendaten in Logs |
| V. Simplicity & observability | PASS | Keine Tabelle, kein Cache; Logzeile `check_in_accepted … method=` bleibt |
| Stack constraints | PASS | Keine neue Abhängigkeit |

Post-design re-check: PASS.

## Entscheidungen (Details in `research.md`)

| # | Entscheidung | Kern |
|---|---|---|
| D1 | „Raum jetzt frei“ als additiver Block in `GET …/check-in` | Seite lädt ohnehin diese Vorschau; ein Request, gleiche Authentifizierung |
| D2 | Vorschlag serverseitig berechnet | Beginn = nächste volle Minute, Ende = min(Beginn+60, nächste Buchung); keine Uhrzeit-Drift/Zeitzonenlogik im Client |
| D3 | `bookable=false`, wenn zum Vorschlagsbeginn keine Dauer bleibt | deckt „Beginn genau in der nächsten Minute“ ab |
| D4 | `GET /api/reservations/{id}/check-in-state` | gleiche Fensterlogik wie `activate`, extrahiert aus `ReservationService` |
| D5 | `activate` bekommt optionalen Body `{method}` | fehlt er → `MANUAL`; `QR`/`NFC` nur vom Frontend nach Weg über Check-in-Seite |
| D6 | Weg zur Methode: Query `via=qr|nfc` | Check-in-Seite hängt es an den „Jetzt buchen“-Link; Raumseite reicht es an `activate` |
| D7 | Wechselzeit (Turnover) | Wechselzeit (Turnover) wird beim Vorschlag nicht berücksichtigt; die bestehende Konfliktprüfung beim Absenden bleibt maßgeblich |

## Project Structure

### Documentation (this feature)

```text
specs/029-spontaneous-booking-checkin/
├── plan.md  research.md  data-model.md  quickstart.md
├── contracts/spontaneous-booking-api.yaml
├── checklists/requirements.md
└── tasks.md              # created by /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/java/at/mci/igp/raumlotse/
├── dto/CheckInPreviewResponse.java        # + Spontaneous-Record
├── dto/ReservationCheckInStateResponse.java   # NEW
├── dto/ActivateReservationRequest.java        # NEW (optional method)
├── service/SpontaneousBookingCalculator.java  # NEW rein: Zeit -> frei/Vorschlag
├── service/CheckInService.java            # preview ergänzt Block
├── service/ReservationService.java        # checkInState(); activate(method)
└── controller/ReservationController.java  # GET …/check-in-state; activate Body optional
backend/src/test/java/…                    # Calculator-, Service-, Controller-Tests

frontend/src/
├── types/checkIn.ts, API/checkIn.ts, API/reservations.ts   # neue Felder/Aufrufe
├── pages/CheckInPage.tsx(+test)           # frei/belegt, „Jetzt buchen“
├── pages/RoomDetailPage.tsx(+test)        # via-Parameter, Frage „Direkt einchecken?“
└── components/DirectCheckInPrompt/        # NEW Frage, Fokus, Ergebnis
```

**Structure Decision**: Bestehende Web-Struktur (backend/ + frontend/); nur additive Änderungen.

## Complexity Tracking

Keine Verstöße.
