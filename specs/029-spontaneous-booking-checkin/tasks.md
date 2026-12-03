---
description: "Tasks for feature 029 – Spontanbuchung per QR-Code/NFC mit direktem Check-in"
---

# Tasks: Spontanbuchung per QR-Code/NFC mit direktem Check-in

**Input**: `specs/029-spontaneous-booking-checkin/` (plan.md, spec.md, research.md, data-model.md, contracts/spontaneous-booking-api.yaml, quickstart.md)

**Tests**: Pflicht (Verfassung I, Test zuerst): Jede Umsetzungsaufgabe wird von einer fehlschlagenden Testaufgabe derselben Phase eingeleitet; der Test muss vor der Umsetzung rot gesehen werden. Befehle: `cd backend && ./mvnw -o test`, `cd frontend && npx vitest run && npx tsc -b && npx eslint .`.

**Pfade**: Backend `backend/src/main/java/at/mci/igp/raumlotse/` (`B/`), Backend-Tests `backend/src/test/java/at/mci/igp/raumlotse/` (`BT/`), Frontend `frontend/src/` (`F/`). Oberfläche auf Deutsch.

**Nicht pushen.** Branch `029-spontaneous-booking-checkin`.

**Bestandsschutz (Leitplanke für ALLE Aufgaben)**: Keine Migration, keine Änderung an `V1…V24`. Keine Änderung an Konfliktprüfung (`findConflictingReservations`), Kulanzzeit, Check-in-Zeiten, `CheckInWindow`-Regeln, `CheckInRequest` (Vor-Ort-Endpunkt verbietet weiter `MANUAL`), `GET /api/rooms/{id}/status`. Antwortformen nur additiv. Bestehende Tests bleiben unverändert grün.

## Phase 1: Setup

- [X] T001 Prüfen, dass `git branch --show-current` = `029-spontaneous-booking-checkin`; Grundlinie festhalten: `cd backend && ./mvnw -o test` und `cd frontend && npx vitest run && npx tsc -b && npx eslint .`
- [X] T002 [P] Typen in `F/types/checkIn.ts` ergänzen nach `contracts/spontaneous-booking-api.yaml`: `SpontaneousBooking` (`free`: boolean, `busyUntil`: string|null, `bookable`: boolean, `suggestedStart`/`suggestedEnd`: string|null), `CheckInPreview.spontaneous: SpontaneousBooking`, `ReservationCheckInState` (`canCheckInNow`: boolean, `opensAt`: string|null, `detail`: string|null); `CheckInMethod` bleibt `'QR' | 'NFC'`, neuer Typ `ActivationMethod = CheckInMethod | 'MANUAL'`

## Phase 2: Foundational

- [X] T003 Fehlschlagenden `BT/service/CheckInWindowStateTest.java`: gemeinsame Zustandsberechnung `ReservationService.checkInState(reservation, now)` liefert dieselben Ergebnisse wie bisherige `activateReservation`-Ablehnungen (vorbei → Konflikttext „Reservierungszeitraum ist bereits vorbei“, verpasst → „abgelaufen“, zu früh → `opensAt` = Beginn − früher Check-in, Raum belegt vor Beginn → `opensAt` = Ende der Belegung, offen → `canCheckInNow=true`)
- [X] T004 `B/service/ReservationService.java`: Fensterprüfung aus `activateReservation` (Zeilen ~296–315) in eine private Methode `checkInState(Reservation, Instant)` mit Rückgabe `ReservationCheckInStateResponse` extrahieren; `activateReservation` wirft aus deren Ergebnis dieselben `ConflictException`-Texte wie bisher (bestehende Tests unverändert grün); neues DTO `B/dto/ReservationCheckInStateResponse.java` (`canCheckInNow`, `opensAt`, `detail`)

**Checkpoint**: Fensterlogik zentral, Verhalten von `activate` unverändert.

## Phase 3: User Story 1 – Freien Raum erkennen und sofort buchen (P1) 🎯 MVP

**Ziel**: Check-in-Seite zeigt „Der Raum ist frei“/„Belegt bis HH:MM“ und „Jetzt buchen“ mit vorbelegtem Formular. **Unabhängiger Test**: freien Raum scannen → „Jetzt buchen“ → Formular mit nächster voller Minute und +60 Min.

- [X] T005 [P] [US1] Fehlschlagenden `BT/service/SpontaneousBookingCalculatorTest.java` (feste `Clock`, reine Logik): frei, keine Folgebuchung → `bookable`, Start = nächste volle Minute, Ende = +60 min; `now` genau auf voller Minute (z. B. 10:00:00) → Start 10:01; Folgebuchung in 30 min → Ende = deren Beginn; Folgebuchung beginnt genau zum Vorschlagsbeginn (nächste Minute) → `free=true`, `bookable=false`, keine Vorschlagszeiten; Folgebuchung beginnt vor Vorschlagsbeginn (z. B. in 20 s) → `bookable=false`; laufende RESERVED/ACTIVE-Buchung irgendeiner Person → `free=false`, `busyUntil` = Ende der laufenden Buchung; mehrere gleichzeitig laufende → `busyUntil` = spätestes Ende (`max`); Ergebnis enthält nie Namen/Titel/IDs
- [X] T006 [P] [US1] `B/service/SpontaneousBookingCalculator.java` (rein, ohne Spring-Abhängigkeit außer `@Component` nicht nötig; Konstante `DEFAULT_DURATION = Duration.ofMinutes(60)`, nicht konfigurierbar) und `B/dto/CheckInPreviewResponse.java` um `record Spontaneous(boolean free, Instant busyUntil, boolean bookable, Instant suggestedStart, Instant suggestedEnd)` und Feld `spontaneous` erweitern; Konstruktor-Aufrufer anpassen
- [X] T007 [US1] Fehlschlagende Tests in `BT/service/CheckInServiceTest.java` und `BT/controller/CheckInControllerTest.java`: `preview` enthält `spontaneous` bei Outcome `NO_MATCH`, `TOO_EARLY`, `EXPIRED`, `READY`; „Raum von anderer Person belegt“ → `free=false`, `busyUntil` gesetzt, JSON enthält keinen Namen/Titel der fremden Buchung; Nicht-Besitzer sieht denselben Block; 401/404 unverändert
- [X] T008 [US1] `B/service/CheckInService.java`: `preview` füllt `spontaneous` über `reservationRepository.findCovering` und neue Repository-Methode `findNextStartingAfter(roomId, instant)` (Beginn der frühesten RESERVED/ACTIVE-Buchung mit `startTime >= instant`, parametrisierte JPQL) in `B/repository/ReservationRepository.java`; Logzeile ohne Personendaten
- [X] T009 [P] [US1] Fehlschlagende Vitest-Tests `F/pages/CheckInPage.test.tsx`: frei + `NO_MATCH` → `role=status` „Der Raum ist frei“ und Link/Button „Jetzt buchen“ mit Ziel `/rooms/:id?start=<ISO>&end=<ISO>&via=qr` (bzw. `nfc` bei `?method=nfc`); belegt → „Belegt bis HH:MM“ (Text), kein „Jetzt buchen“, weiterhin Link „Raum jetzt buchen“ zur Raumseite; frei + `TOO_EARLY` → bestehende Meldung **und** „Jetzt buchen“; frei + `EXPIRED` → Meldung **und** „Jetzt buchen“; belegt + `TOO_EARLY`/`EXPIRED` → kein „Jetzt buchen“; frei + `READY` → Check-in-Button bleibt Hauptaktion, kein „Jetzt buchen“; `bookable=false` bei `free=true` → kein „Jetzt buchen“, Link zur Raumseite; Seite löst beim Laden keinen POST aus; Aktionselemente `min-height` ≥ 44 px (Klasse), axe ohne Verstöße
- [X] T010 [US1] `F/pages/CheckInPage.tsx` (+ `F/pages/CheckInPage.css` falls Stil nötig): Statusabschnitt aus `preview.spontaneous` rendern, „Jetzt buchen“-Link mit `start`, `end`, `via`; bestehende Zweige unverändert lassen; Statusmeldungen `role=status`, Fehler `role=alert`; Text statt nur Farbe
- [X] T011 [P] [US1] Fehlschlagenden Test `F/pages/RoomDetailPage.test.tsx`: Aufruf `?start=…&end=…` füllt Beginn/Ende des Formulars vor, Felder bleiben änderbar (vorhandenes Verhalten abgesichert; ungültige/umgekehrte Werte → leeres Formular)

**Checkpoint**: Spontanbuchung bis zum gespeicherten Termin nutzbar (MVP).

## Phase 4: User Story 3 – Direkt nach der Buchung einchecken (P1)

**Ziel**: Frage „Direkt einchecken?“ mit korrekt gespeicherter Methode. **Unabhängiger Test**: Buchung mit Beginn in nächster Minute → „Jetzt einchecken“ → ACTIVE, Geräte-Ergebnis.

- [X] T012 [P] [US3] Fehlschlagende Tests `BT/controller/ReservationControllerTest.java`/`BT/service/ReservationServiceTest.java`: `GET /api/reservations/{id}/check-in-state` → 200 `canCheckInNow=true` bei Beginn in nächster Minute und freiem Raum; `false` + `opensAt` bei Beginn in 2 h; `false` + Text „Der Raum ist noch belegt“ bei laufender fremder Buchung; Nicht-Besitzer ohne Admin → 403; unbekannt → 404; 401. `POST …/activate` ohne Body → `MANUAL`; Body `{"method":"QR"}` → `checkInMethod=QR`; `NFC` → `NFC`; unbekannter Wert → 400; Body optional (leerer Body ok); 409-Texte unverändert; Nicht-Besitzer → 403
- [X] T013 [US3] `B/controller/ReservationController.java`: `GET /api/reservations/{reservationId}/check-in-state` (Besitzer/Admin über `findManageableOrThrow`/`ReservationAccessPolicy`); `activateReservation` nimmt `@RequestBody(required = false) ActivateReservationRequest`; neues `B/dto/ActivateReservationRequest.java` (`CheckInMethod method`, nullable → `MANUAL`); `B/service/ReservationService.java#activateReservation(id, actor, method)` übergibt Methode an `recordCheckIn`; `B/service/RoleAccessFilter.java` additiv: `GET /api/reservations/[^/]+/check-in-state` = `IDENTITY`; Test in `BT/security/AuthorizationMatrixTest.java` ergänzen
- [X] T014 [P] [US3] `F/API/reservations.ts`: `getReservationCheckInState(id)` und `activateReservation(id, method?)` (Body nur mit Methode senden) mit Tests in `F/API/reservations.test.ts` (zod/Parsing, Methode im Body, ohne Methode kein Body)
- [X] T015 [P] [US3] Fehlschlagende Tests `F/components/DirectCheckInPrompt/DirectCheckInPrompt.test.tsx`: bei `canCheckInNow` erscheint Überschrift „Direkt einchecken?“ (bekommt Fokus), Buttons „Jetzt einchecken“ und „Später“ (≥ 44 px); „Später“ blendet Frage aus, Buchung bleibt; „Jetzt einchecken“ ruft `activateReservation(id, method)` mit `QR`/`NFC`/`undefined` je `via`, zeigt `role=status` „Anwesenheit bestätigt …“ und Geräte-Icons; Gerätefehler → `role=alert` mit Liste wie auf der Check-in-Seite; 409 → `role=alert` mit Servertext, Button wieder bedienbar; `canCheckInNow=false` mit `opensAt` → Text „Check-in ab HH:MM möglich“ ohne Buttons; Zustand wird nur nach erfolgreicher Buchung geladen; axe
- [X] T016 [US3] `F/components/DirectCheckInPrompt/DirectCheckInPrompt.tsx` (+ CSS): Props `reservation`, `method?: 'QR'|'NFC'`, `onDismiss`; lädt `getReservationCheckInState`, Fokus per `useEffect` auf Überschrift (`tabIndex={-1}`), Ergebnisdarstellung wiederverwendbar aus `CheckInPage` (Geräte-Namen-Map in kleine geteilte Hilfsdatei `F/utils/deviceNames.ts` auslagern, `CheckInPage` darauf umstellen)
- [X] T017 [US3] Fehlschlagender Test in `F/pages/RoomDetailPage.test.tsx`: nach erfolgreichem Absenden (`onSaved`) erscheint `DirectCheckInPrompt` mit Fokus; `?via=qr` → Aktivierung mit `QR`, `?via=nfc` → `NFC`, ohne → `MANUAL`; Formular wird wie bisher zurückgesetzt
- [X] T018 [US3] `F/pages/RoomDetailPage.tsx`: gespeicherte Buchung in State halten, `via` aus `searchParams` lesen (nur `qr`/`nfc` erlaubt, sonst ignorieren), `DirectCheckInPrompt` nach der Erfolgsmeldung rendern; bestehende Erfolgsmeldung bleibt

> Ergänzung bei der Umsetzung: `ReservationResponse` bekam ein optionales Feld `failedDevices` (nur gesetzt, wenn Geräte beim In-App-Check-in nicht quittierten), damit die Frage „Direkt einchecken?“ Geräte-Fehler wie die Check-in-Seite anzeigen kann (FR-011). Bestehende Controller-Tests für `activate` wurden auf die neue Signatur `activateReservation(id, actor, method)` umgestellt.

## Phase 5: User Story 2 – Eigene frühere/spätere Buchung (P2)

**Ziel**: „Jetzt buchen“ auch bei „zu früh“/„abgelaufen“. Frontend-Verhalten ist durch T009/T010 bereits abgedeckt; hier die Absicherung auf Serverseite und Ende-zu-Ende.

- [X] T019 [P] [US2] Fehlschlagende Integrationstests `BT/PresenceCheckInIntegrationTest.java` (additiv): Person mit eigener späterer Buchung (TOO_EARLY) und freiem Raum → `spontaneous.bookable=true`; mit abgelaufener Buchung (EXPIRED) → `bookable=true`; Raum von anderer Person belegt → `free=false`; anschließend `POST /api/rooms/{id}/reservations` mit `suggestedStart/End` → 201, `GET …/check-in-state` → `canCheckInNow=true`, `POST …/activate {"method":"QR"}` → Status ACTIVE, `check_in_method='QR'`, Geräte geschaltet; Beginn genau in nächster Minute wird vom Server akzeptiert (Beginn > jetzt), Beginn = jetzt wird abgelehnt (unveränderte Meldung)
- [X] T020 [US2] (keine Lücken, keine Änderung nötig) Falls T019 Lücken zeigt: nur in `B/service/CheckInService.java`/`SpontaneousBookingCalculator.java` nachbessern (keine Änderung der Konfliktprüfung)

## Phase 6: Polish & Cross-Cutting

- [ ] T021 [P] (offen: manuelle Prüfung am Gerät) Barrierefreiheit manuell prüfen (Tastatur: Tab-Reihenfolge, Fokus auf „Direkt einchecken?“, sichtbarer Fokusring; Screenreader-Ansagen `role=status`/`alert`; 44-px-Ziele; Mobilansicht 360 px) und in `quickstart.md` abhaken
- [ ] T022 [P] (entfällt vorerst: `helpContent.ts` enthält keinen Check-in-Text, den man ergänzen könnte) Hilfe-Text in `F/pages/helpContent.ts` ergänzen (Spontanbuchung am Raum, direkter Check-in) mit Test-Anpassung in `F/pages/HelpPage.test.tsx`, falls Inhalte geprüft werden
- [X] T023 (automatisierter Teil erledigt: Backend 1146 Tests, Frontend 825 Tests, tsc, eslint grün; manuelle Szenarien 1–7 stehen aus) Gesamtlauf: `cd backend && ./mvnw -o test`; `cd frontend && npx vitest run && npx tsc -b && npx eslint .`; Szenarien 1–7 aus `quickstart.md` manuell durchgehen
- [ ] T024 (entfällt: README/docs beschreiben den Check-in-Ablauf nicht) `README`/Doku nur anpassen, falls dort Check-in-Ablauf beschrieben ist (`grep -n "Check-in" README.md docs/*.md`)

## Abhängigkeiten

- Phase 1 → Phase 2 (T003/T004 blockieren US3 und T019) → US1 (Phase 3) und US3 (Phase 4) können danach parallel laufen; US3 nutzt für den QR/NFC-Fluss `via` aus US1 (T010).
- Phase 5 benötigt Phase 3 und 4. Polish zuletzt.
- Innerhalb einer Phase: Test-Aufgaben vor Umsetzung; `[P]` = andere Dateien, keine offenen Abhängigkeiten.

## Parallele Beispiele

- Nach T004: T005, T006, T009, T011, T012, T014, T015 gleichzeitig (verschiedene Dateien).
- Backend (T005–T008, T012–T013) und Frontend (T009–T011, T014–T018) laufen parallel, sobald `contracts/` feststeht.

## Umsetzungsstrategie

1. **MVP**: Phase 1–3 (US1): Spontanbuchung mit vorbelegtem Formular und Raumstatus.
2. **Inkrement 2**: Phase 4 (US3): direkter Check-in inkl. Methode.
3. **Inkrement 3**: Phase 5 (US2): Absicherung der Sonderfälle, Phase 6 Polish.
