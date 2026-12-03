# Feature Specification: Spontanbuchung per QR-Code/NFC mit direktem Check-in

**Feature Branch**: `029-spontaneous-booking-checkin`

**Created**: 2026-12-03

**Status**: Draft

**Input**: User description: "Spontanbuchung per QR-Code/NFC mit direktem Check-in. Die Check-in-Seite eines Raums soll anzeigen, ob der Raum jetzt frei ist, und per „Jetzt buchen“ ein vorbelegtes Buchungsformular öffnen. Nach der Buchung wird direkt der Check-in angeboten."

## Kontext

Der Projektauftrag verlangt spontane Buchungen. Heute führt die Check-in-Seite eines Raums (geöffnet über QR-Code oder NFC-Tag am Raum) nur dann zur Buchung, wenn die Person heute keine eigene passende Buchung hat. Der Link „Raum jetzt buchen“ öffnet die Raumseite mit leerem Formular; Beginn und Ende müssen von Hand eingegeben werden, und der Beginn muss in der Zukunft liegen. Ob der Raum gerade wirklich frei ist, wird nicht geprüft.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Freien Raum am Raum erkennen und sofort buchen (Priority: P1)

Als Person vor einem Raum scanne ich per Handy den QR-Code oder NFC-Tag. Die Seite sagt mir, ob der Raum jetzt frei ist. Ist er frei und habe ich keine eigene Buchung im Check-in-Fenster, sehe ich „Der Raum ist frei“ und die Hauptaktion „Jetzt buchen“. Diese öffnet das Buchungsformular des Raums mit sinnvoll vorbelegter Zeit.

**Why this priority**: Das ist der Kern der Spontanbuchung und erfüllt die Anforderung des Projektauftrags.

**Independent Test**: Als angemeldete Person ohne eigene Buchung die Check-in-Seite eines freien Raums öffnen, „Jetzt buchen“ wählen und prüfen, dass das Formular mit Beginn = nächste volle Minute und Ende = Beginn + 60 Minuten (höchstens bis zur nächsten Buchung) erscheint.

**Acceptance Scenarios**:

1. **Given** der Raum hat jetzt keine aktive oder laufende Buchung und die Person hat keine eigene Buchung im Check-in-Fenster, **When** sie die Check-in-Seite öffnet, **Then** steht dort „Der Raum ist frei“ und eine Hauptaktion „Jetzt buchen“.
2. **Given** der Raum ist durch eine Buchung irgendeiner Person belegt, **When** die Seite geöffnet wird, **Then** steht dort „Belegt bis HH:MM“ und der Weg zur normalen Buchung (Raumseite) bleibt erreichbar; „Jetzt buchen“ erscheint nicht.
3. **Given** der Raum ist frei, **When** die Person „Jetzt buchen“ wählt, **Then** öffnet das normale Buchungsformular mit Beginn = nächste volle Minute nach dem aktuellen Zeitpunkt und Ende = Beginn + 60 Minuten.
4. **Given** die nächste Buchung des Raums beginnt in weniger als 60 Minuten nach dem vorbelegten Beginn, **When** das Formular geöffnet wird, **Then** endet die Vorbelegung zum Beginn dieser Buchung.
5. **Given** das vorbelegte Formular, **When** die Person Dauer, Veranstaltungstitel, Teilnehmende, Sitzordnung, Ausstattung oder E-Mail-Bestätigung ändert, **Then** ist dies möglich; alle bestehenden Pflichtfelder und Prüfungen (Konflikte, Kapazität, öffentlicher Titel ohne Personennamen) gelten unverändert.
6. **Given** die Anzeige „frei“ oder „belegt“, **When** sie dargestellt wird, **Then** enthält sie keine Personendaten, nur den Status und bei „belegt“ die Endzeit.

---

### User Story 2 - „Jetzt buchen“ trotz eigener Buchung im Raum (Priority: P2)

Als Person mit einer eigenen späteren oder bereits abgelaufenen Buchung in diesem Raum möchte ich trotzdem spontan buchen können, wenn der Raum jetzt frei ist.

**Why this priority**: Häufiger Randfall am Raum; ohne ihn wäre die Spontanbuchung genau dann blockiert, wenn die Person schon Bezug zum Raum hat.

**Independent Test**: Mit einer eigenen Buchung später am Tag (Check-in „zu früh“) bzw. einer abgelaufenen Buchung die Check-in-Seite eines freien Raums öffnen und prüfen, dass Meldung und „Jetzt buchen“ gemeinsam sichtbar sind.

**Acceptance Scenarios**:

1. **Given** die Person hat heute eine eigene spätere Buchung im Raum (Check-in zu früh) und der Raum ist jetzt frei, **When** sie die Seite öffnet, **Then** bleibt die bestehende Meldung zur eigenen Buchung sichtbar und zusätzlich erscheint „Jetzt buchen“.
2. **Given** die eigene Buchung ist abgelaufen und der Raum ist jetzt frei, **When** die Seite geöffnet wird, **Then** bleibt die Meldung „abgelaufen“ sichtbar und „Jetzt buchen“ erscheint zusätzlich.
3. **Given** die eigene Buchung ist im Check-in-Fenster, **When** die Seite geöffnet wird, **Then** steht der bisherige Check-in im Vordergrund (keine Änderung gegenüber heute).
4. **Given** der Raum ist belegt, **When** die Person eine eigene spätere oder abgelaufene Buchung hat, **Then** erscheint kein „Jetzt buchen“, aber „Belegt bis HH:MM“.

---

### User Story 3 - Direkt nach der Buchung einchecken (Priority: P1)

Als Person, die gerade gebucht hat, möchte ich ohne Umweg einchecken, damit Licht und Lüftung sofort eingeschaltet werden.

**Why this priority**: Schließt die Spontanbuchung ab; ohne diesen Schritt müsste die Person nach der Buchung erneut die Check-in-Seite aufrufen.

**Independent Test**: Eine Buchung mit Beginn in der nächsten Minute anlegen, in der Frage „Direkt einchecken?“ „Jetzt einchecken“ wählen und prüfen, dass die Buchung aktiv wird und das Geräte-Ergebnis angezeigt wird.

**Acceptance Scenarios**:

1. **Given** die Buchung wurde erfolgreich angelegt und der Check-in ist laut Einstellung bereits möglich (Beginn höchstens X Minuten in der Zukunft, kein anderes laufendes Vorhaben im Raum), **When** die Bestätigung erscheint, **Then** fragt die Seite „Direkt einchecken?“ mit den Aktionen „Jetzt einchecken“ und „Später“, und der Fokus liegt auf dieser Frage.
2. **Given** die Frage wird angezeigt, **When** die Person „Jetzt einchecken“ wählt, **Then** wird die Buchung aktiv, Licht und Lüftung werden geschaltet, und Geräte-Ergebnis sowie Fehler werden wie auf der Check-in-Seite angezeigt.
3. **Given** die Frage wird angezeigt, **When** die Person „Später“ wählt, **Then** bleibt die Buchung reserviert und die Frage verschwindet.
4. **Given** der Beginn liegt außerhalb des Check-in-Fensters, **When** die Bestätigung erscheint, **Then** entfällt die Frage, und es steht dort, ab wann der Check-in möglich ist.
5. **Given** die Buchung wurde über die Check-in-Seite per QR-Code ausgelöst, **When** der direkte Check-in erfolgt, **Then** wird die Methode „QR“ gespeichert; bei NFC „NFC“; bei Buchung ohne diesen Weg „In-App“ (vorhandener Wert MANUAL).
6. **Given** jemand anderes als der Buchende oder ein Administrator, **When** er den Check-in versucht, **Then** wird er verweigert, wie bisher.

---

### Edge Cases

- **Beginn in der nächsten Minute**: Der vorbelegte Beginn ist die nächste volle Minute. Hat der Raum eine Buchung, die genau zu diesem Zeitpunkt beginnt, gilt der Raum zu diesem Zeitpunkt als belegt; „Jetzt buchen“ wird nicht angeboten, die Seite verweist auf die normale Buchung.
- **Zeit vergeht bis zum Absenden**: Liegt der vorbelegte Beginn beim Absenden nicht mehr in der Zukunft, wird er abgelehnt wie bisher; die Person erhält eine verständliche Meldung und kann den Beginn anpassen.
- **Raum zwischenzeitlich belegt**: Wird der Raum zwischen Anzeige und Absenden von jemand anderem gebucht, greift die bestehende Konfliktprüfung.
- **Raum von anderer Person belegt**: Anzeige „Belegt bis HH:MM“ ohne Namen oder Titel der Buchung.
- **Mehrere aufeinanderfolgende Buchungen**: „Belegt bis“ nennt das Ende der aktuell laufenden Buchung, auch wenn direkt danach eine weitere beginnt.
- **Status nicht ermittelbar**: Kann der Raumstatus nicht ermittelt werden, bleibt der bisherige Ablauf sichtbar und es erscheint ein Hinweis; „Jetzt buchen“ wird nicht angeboten.
- **Link-Vorschau/Aufruf ohne Interaktion**: Das Öffnen der Seite löst weder Buchung noch Check-in aus.
- **Check-in schlägt fehl** (z. B. Gerätefehler): Die Buchung bleibt bestehen; Fehler wird als Meldung angezeigt, Wiederholen ist möglich.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Die Check-in-Seite MUSS ermitteln, ob der Raum jetzt frei ist (keine aktive oder laufende Buchung irgendeiner Person), und dies als Text anzeigen: „Der Raum ist frei“ oder „Belegt bis HH:MM“.
- **FR-002**: Die Statusanzeige DARF keine Personendaten enthalten (keine Namen, Titel, Kontaktdaten).
- **FR-003**: Bei freiem Raum und ohne eigene Buchung im Check-in-Fenster MUSS die Seite die Hauptaktion „Jetzt buchen“ anbieten.
- **FR-004**: Bei belegtem Raum MUSS die Seite weiterhin den Weg zur normalen Buchung (Raumseite) anbieten und „Jetzt buchen“ NICHT anzeigen.
- **FR-005**: Bei freiem Raum MUSS „Jetzt buchen“ auch erscheinen, wenn die Person eine eigene spätere Buchung (Check-in zu früh) oder eine eigene abgelaufene Buchung im Raum hat; die bestehende Meldung zur eigenen Buchung MUSS sichtbar bleiben.
- **FR-006**: „Jetzt buchen“ MUSS das normale Buchungsformular des Raums mit Beginn = nächste volle Minute und Ende = Beginn + 60 Minuten öffnen. Die Dauer von 60 Minuten ist fest und nicht einstellbar.
- **FR-007**: Beginnt die nächste Buchung des Raums vor Ablauf der 60 Minuten, MUSS das vorbelegte Ende auf deren Beginn begrenzt werden.
- **FR-008**: Alle Felder des Formulars (Beginn, Ende, Veranstaltungstitel, Teilnehmende, Sitzordnung, Ausstattung, E-Mail-Bestätigung) MÜSSEN änderbar bleiben; bestehende Pflichtfelder und Prüfungen (Konflikte, Kapazität, öffentlicher Titel ohne Personennamen) MÜSSEN unverändert gelten.
- **FR-009**: Nach erfolgreicher Buchung MUSS die Buchungsseite „Direkt einchecken?“ mit „Jetzt einchecken“ und „Später“ anzeigen, aber nur, wenn der Check-in für die neue Buchung im Check-in-Fenster möglich ist (ab X Minuten vor Beginn laut Einstellung, kein anderes laufendes Vorhaben im Raum).
- **FR-010**: Liegt der Beginn außerhalb des Check-in-Fensters, MUSS statt der Frage ein Text angezeigt werden, ab wann der Check-in möglich ist.
- **FR-011**: „Jetzt einchecken“ MUSS dieselbe Check-in-Logik wie der bisherige In-App-Check-in verwenden: Buchung wird aktiv, Licht und Lüftung werden geschaltet, Geräte-Ergebnis und Fehler werden wie auf der Check-in-Seite angezeigt.
- **FR-012**: Die Check-in-Methode MUSS „QR“ bzw. „NFC“ sein, wenn die Buchung über die Check-in-Seite mit dieser Methode ausgelöst wurde, sonst „In-App“. Dafür wird kein neuer Methodenwert eingeführt; „In-App“ entspricht dem vorhandenen Wert MANUAL.
- **FR-013**: Ein Beginn in der Vergangenheit MUSS unzulässig bleiben. Konfliktprüfung, Kulanzzeit und Check-in-Zeiten ändern sich nicht.
- **FR-014**: Check-in MUSS nur durch den Buchenden oder einen Administrator möglich sein.
- **FR-015**: Das bloße Öffnen der Seite oder einer Link-Vorschau DARF weder Buchung noch Check-in auslösen; beides erfordert eine ausdrückliche Bestätigung.
- **FR-016**: Barrierefreiheit: Status und Hinweise MÜSSEN als Text (nicht nur Farbe) erscheinen; alles ist per Tastatur bedienbar; nach erfolgreicher Buchung liegt der Fokus auf der Frage „Direkt einchecken?“; Statusmeldungen nutzen role=status, Fehler role=alert; Bedienelemente sind mindestens 44 px hoch/breit.
- **FR-017**: Die Oberfläche MUSS mobil zuerst gestaltet und auf Deutsch sein.
- **FR-018**: Die Verfahrensweise für die Raumfreiheits-Prüfung (neuer Endpunkt oder Erweiterung der bestehenden Check-in- bzw. Status-Abfrage) ist eine Planungsentscheidung. Tests MÜSSEN abdecken (Frontend: frei/belegt/zu früh/abgelaufen und Frage nach Buchung; Backend: Freiheitsprüfung und Check-in direkt nach Buchung, inkl. „Beginn genau in der nächsten Minute“ und „Raum von anderer Person belegt“).

### Key Entities

- **Raumstatus (jetzt)**: Aktueller Zustand eines Raums: frei oder belegt, bei belegt das Ende der laufenden Belegung; optional der Beginn der nächsten Buchung zur Begrenzung der Vorbelegung. Enthält keine Personendaten.
- **Spontanbuchung**: Normale Buchung, deren Beginn die nächste volle Minute ist und deren Standarddauer 60 Minuten beträgt.
- **Check-in-Methode**: QR, NFC oder In-App (vorhandener Wert MANUAL), wird beim Wechsel von reserviert zu aktiv einmalig gespeichert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Person kann am freien Raum vom Scan des Codes bis zur bestätigten Buchung in unter 60 Sekunden gelangen, ohne Beginn und Ende von Hand einzugeben.
- **SC-002**: Eine Person kann nach der Buchung mit einer einzigen weiteren Bestätigung einchecken, ohne die Seite erneut aufzurufen.
- **SC-003**: In 100 % der Fälle zeigt die Seite den Zustand frei oder belegt als Text, ohne Personendaten.
- **SC-004**: In 100 % der Spontanbuchungen liegt der vorbelegte Beginn in der Zukunft und das vorbelegte Ende überschneidet keine andere Buchung.
- **SC-005**: Alle Bedienelemente sind per Tastatur erreichbar, mindestens 44 px groß, und Statusmeldungen werden von Screenreadern angekündigt.
- **SC-006**: Alle Fälle frei, belegt, zu früh, abgelaufen sowie Beginn in der nächsten Minute und Raum von anderer Person belegt sind durch automatisierte Tests abgedeckt.

## Assumptions

- „Standarddauer“ ist 60 Minuten, nicht einstellbar (vom Auftraggeber entschieden).
- Die Check-in-Methodenwerte QR, NFC und MANUAL existieren bereits; MANUAL gilt als „In-App“.
- Das Check-in-Fenster (X Minuten vor Beginn) ist bereits konfigurierbar und wird nicht geändert.
- Nutzende sind angemeldet; ohne Anmeldung gilt der bestehende Anmeldeablauf.
- „Frei“ bedeutet: im aktuellen Moment keine aktive oder laufende Buchung; Buchungen in der Zukunft verhindern „frei“ nicht, begrenzen aber die Vorbelegung.
- Nicht im Umfang: Änderungen an Konfliktprüfung, Kulanzzeit, Check-in-Zeiten, Rechtekonzept.
