# Feature Specification: Etagendisplay – Aktualisierungsintervall per URL-Parameter

**Feature Branch**: `030-floor-display-refresh-param`

**Created**: 2026-12-03

**Status**: Draft

**Input**: User description: "Etagendisplay: Aktualisierungsintervall per URL-Parameter einstellbar (`#token=…&refresh=15`), Standard 60 Sekunden, Bereich 5 bis 300 Sekunden, Rücksicht auf Netzfehler und Rate-Limit (429), Dokumentation ergänzen."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Aktualisierungsfrequenz je Display wählen (Priority: P1)

Eine Administratorin richtet ein Etagendisplay ein und hängt `&refresh=15` an die Adresse. Das Display lädt seine Daten dann alle 15 Sekunden neu, sodass neue Buchungen und Freigaben nach wenigen Sekunden sichtbar sind. Ein E-Paper-Display bekommt dagegen z. B. `&refresh=300` und lädt selten nach.

**Why this priority**: Das ist der Kern des Features und erfüllt die Anforderung nach zeitnahen Aktualisierungen, ohne dass jedes Display gleich oft laden muss.

**Independent Test**: Display mit `#token=…&refresh=15` öffnen, im Hintergrund eine Buchung anlegen; die Anzeige zeigt sie spätestens nach 15 Sekunden (plus Ladezeit).

**Acceptance Scenarios**:

1. **Given** ein Display mit `refresh=15`, **When** 15 Sekunden vergehen, **Then** lädt das Display die Daten neu und die gerade angezeigte Seite bleibt erhalten.
2. **Given** ein Display ohne `refresh`, **When** Zeit vergeht, **Then** lädt es wie bisher alle 60 Sekunden nach.
3. **Given** ein Display mit `refresh=15&interval=12`, **When** es läuft, **Then** wechseln die Seiten alle 12 Sekunden und die Daten werden alle 15 Sekunden geladen, unabhängig voneinander.

---

### User Story 2 - Ungültige Werte werden abgefangen (Priority: P2)

Tippfehler in der Adresse dürfen das Display nicht lahmlegen oder zu Dauerabfragen führen.

**Why this priority**: Schützt Server und Display vor Fehlkonfiguration.

**Independent Test**: Displays mit `refresh=1`, `refresh=9999`, `refresh=abc`, `refresh=` öffnen und das tatsächliche Intervall prüfen.

**Acceptance Scenarios**:

1. **Given** `refresh=1`, **Then** gilt 5 Sekunden.
2. **Given** `refresh=9999`, **Then** gilt 300 Sekunden.
3. **Given** `refresh=abc` oder leer, **Then** wird der Wert ignoriert und es gilt 60 Sekunden.
4. **Given** `token`, `interval` und `refresh` gemeinsam in beliebiger Reihenfolge, **Then** werden alle drei unabhängig voneinander ausgewertet.

---

### User Story 3 - Robustes Verhalten bei Störungen (Priority: P2)

Bei Netzproblemen oder wenn der Server die Abrufe begrenzt, bleibt die Anzeige stabil und verschärft das Problem nicht.

**Why this priority**: Ein kurzes Intervall erhöht das Risiko, das Rate-Limit zu erreichen; das Display muss darauf höflich reagieren.

**Independent Test**: Netz trennen bzw. Server mit 429 und `Retry-After` antworten lassen und die Zeitpunkte der nächsten Abrufe prüfen.

**Acceptance Scenarios**:

1. **Given** ein Netzfehler beim Nachladen, **Then** bleibt der letzte Stand sichtbar, „Verbindung unterbrochen“ erscheint, und der nächste Versuch erfolgt erst zum regulären Intervall (keine Wiederholungsserie).
2. **Given** eine Antwort 429 mit `Retry-After: 90` bei `refresh=15`, **Then** erfolgt der nächste Versuch frühestens nach 90 Sekunden; danach gilt wieder das eingestellte Intervall.
3. **Given** eine Antwort 429 ohne `Retry-After`, **Then** erfolgt der nächste Versuch zum nächsten regulären Intervall.
4. **Given** der Tab ist im Hintergrund, **Then** lädt das Display normal weiter.

---

### User Story 4 - Dokumentation und Hinweise zum Rate-Limit (Priority: P3)

Die Einrichtungsanleitung erklärt `refresh` neben `interval` samt Standard, Grenzen, einem Beispiel (15 Sekunden) und dem Zusammenhang mit dem Rate-Limit pro Adresse.

**Why this priority**: Ohne Doku bleibt der Parameter unentdeckt; die Rate-Limit-Hinweise verhindern Fehlkonfiguration bei vielen Displays hinter einer Adresse.

**Independent Test**: `docs/ETAGENDISPLAY-EINRICHTUNG.md` (sowie README/Hilfetext, falls `interval` dort vorkommt) enthält die genannten Angaben auf Deutsch.

**Acceptance Scenarios**:

1. **Given** die Anleitung, **When** man den Abschnitt zu Optionen liest, **Then** findet man `refresh`, Standard (60 s), Grenzen (5–300 s) und das Beispiel `…#token=…&refresh=15`.
2. **Given** die Anleitung, **Then** nennt sie die Zahl der Displays, die sich hinter einer gemeinsamen Adresse bei gegebenem Intervall und Standard-Limit (30 Abrufe/Minute) betreiben lassen.

---

### Edge Cases

- `refresh` doppelt in der Adresse: der erste Wert gilt (wie bei `interval`, bei der Umsetzung zu prüfen).
- Dezimalwerte (`refresh=7.5`): gelten als ungültig und werden ignoriert, sofern nicht ganzzahlig.
- 401 (Token widerrufen) bleibt unverändert und wird durch das Intervall nicht beeinflusst.
- `Retry-After` größer als das reguläre Intervall: die längere Wartezeit gilt; die Wartezeit wird auf höchstens 300 Sekunden begrenzt.
- Tab ist inaktiv und der Browser drosselt Timer: Aktualisierung kann verspätet erfolgen; das ist akzeptiert.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Das Display MUSS im URL-Fragment einen Parameter `refresh` (Sekunden) auswerten, der festlegt, wie oft Daten vom Server neu geladen werden. Der Parameter wird nie an einen Server gesendet.
- **FR-002**: Ohne gültigen `refresh` MUSS das Intervall 60 Sekunden betragen (keine Verhaltensänderung bestehender Displays).
- **FR-003**: Werte unter 5 MÜSSEN auf 5, Werte über 300 auf 300 gesetzt werden; nicht numerische oder leere Werte MÜSSEN ignoriert werden (Standard).
- **FR-004**: `refresh` MUSS unabhängig von `interval` (Seitenwechsel) und `token` funktionieren; `interval` und Token-Verarbeitung bleiben unverändert.
- **FR-005**: Bei jedem Intervall MUSS der Feed neu geladen werden; die aktuell angezeigte Seite MUSS erhalten bleiben.
- **FR-006**: Bei Netzfehlern MUSS der letzte Stand sichtbar bleiben, „Verbindung unterbrochen“ MUSS wie bisher erscheinen, und das Intervall DARF NICHT verkürzt werden.
- **FR-007**: Bei HTTP 429 MUSS das Display den nächsten Versuch frühestens nach der von `Retry-After` genannten Zeit durchführen, sonst zum nächsten regulären Intervall.
- **FR-008**: Das Display MUSS auch im Hintergrund-Tab normal weiterladen; es gibt keine neue Sichtbarkeitslogik.
- **FR-009**: Ein einzelnes Display DARF bei jedem erlaubten `refresh`-Wert das Rate-Limit (Standard 30 Abrufe/Minute je Client) nicht überschreiten. Bei 5 Sekunden sind das 12 Abrufe/Minute.
- **FR-010**: Die Dokumentation MUSS angeben, wie viele Displays sich bei einem Intervall hinter einer gemeinsamen Adresse (NAT) betreiben lassen: Abrufe pro Display und Minute = 60 ÷ Intervall; höchstens Limit ÷ diesen Wert Displays (Standard-Limit 30: bei 5 s 2 Displays, bei 15 s 7, bei 60 s 30) und auf `DISPLAY_RATE_LIMIT_PER_MINUTE` als Stellschraube hinweisen.
- **FR-011**: Token, Autorisierung und ausgelieferte Daten DÜRFEN NICHT verändert werden. Das Türschild (TRMNL), Konfliktprüfung, Check-in-Zeiten und Kulanzzeit bleiben unberührt. Kein Push-Mechanismus.
- **FR-012**: `docs/ETAGENDISPLAY-EINRICHTUNG.md` MUSS `refresh` neben `interval` beschreiben (Standard, Grenzen, Beispiel 15 Sekunden, Rate-Limit-Hinweis); README und Hilfetext MÜSSEN ergänzt werden, wo `interval` vorkommt. Alle Texte auf Deutsch.
- **FR-013**: Der Admin-Dialog unter Administration → Etagen-Displays und die einmalig angezeigte Adresse bleiben unverändert; `refresh` wird nur in der Dokumentation beschrieben (entschieden).
- **FR-014**: Die Grenzen 5 und 300 Sekunden bleiben (entschieden); die Wirkung auf mehrere Displays hinter einer Adresse wird nur dokumentiert (siehe FR-010).

### Key Entities

- **Anzeige-Einstellungen (URL-Fragment)**: `token` (Zugang), `interval` (Sekunden je Seite, 5–60, Standard 12), `refresh` (Sekunden zwischen Datenabrufen, 5–300, Standard 60). Leben ausschließlich im Browser des Displays.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Mit `refresh=15` erscheint eine neue Buchung oder Freigabe innerhalb von 20 Sekunden auf dem Display (bisher bis zu 60).
- **SC-002**: Bestehende Displays ohne `refresh` verhalten sich unverändert (Abruf alle 60 Sekunden).
- **SC-003**: 100 % der geprüften ungültigen Eingaben (zu klein, zu groß, nicht numerisch, leer) führen zu einem gültigen Intervall zwischen 5 und 300 Sekunden.
- **SC-004**: Ein einzelnes Display löst bei keinem erlaubten Wert das Rate-Limit aus (höchstens 12 Abrufe/Minute bei Standardlimit 30).
- **SC-005**: Nach einem Netzfehler oder 429 erfolgt innerhalb eines Intervalls höchstens ein weiterer Abruf; bei `Retry-After` kein Abruf davor.
- **SC-006**: Eine Administratorin findet in der Anleitung Standard, Grenzen, Beispiel und Rate-Limit-Hinweis ohne weitere Quellen.

## Assumptions

- Standardwert bleibt 60 Sekunden (entschieden).
- Das Backend-Rate-Limit zählt Abrufe pro Client-Adresse; Standard 30 pro Minute, konfigurierbar über `DISPLAY_RATE_LIMIT_PER_MINUTE`.
- Die Grenzen sind inklusiv (5 und 300 gültig); nur ganze Zahlen sind gültig.
- Das Backend wird nicht verändert; die Änderung liegt im Frontend und der Dokumentation.
- Tests (Vitest): Parsen von `refresh` (fehlt, gültig, <5, >300, nicht numerisch, kombiniert mit `interval` und `token`), Nachladen im Intervall (Fake-Timer), Netzfehler und 429.
