# Feature Specification: Etagen-Display (Floor Display)

**Feature Branch**: `027-floor-display` (abgezweigt von `026-trmnl-display-token`)

**Created**: 2026-12-03

**Status**: Draft

**Input**: User description: "Feature 027 – Etagen-Display. Baut auf Feature 026 (Display-Token, Türschild) auf. Die Etagen-Anzeige nach dem Design-Canvas „Raumlotse Designsystem“ (Board „Etagenanzeige“) als Webseite für einen normalen Bildschirm (Monitor/Tablet im Kiosk-Browser, dauerhaft an): eine Übersicht aller Räume einer Etage mit aktuellem Status und Veranstaltungstitel; passen die Einträge nicht auf eine Seite, wechseln mehrere Seiten durch. Zugang per Token. Ergänzung (Rückmeldung): Richtungspfeile, Entfernung und Laufzeit zu jedem Raum sind wichtig und gehören in den Umfang. Dafür wird jedes Etagen-Display mit Standort auf der Karte der Etage platziert und an das Wegenetz angebunden; bestehende Karten, Markierungen und gezeichnete Wege dürfen dabei nicht verändert oder zerstört werden. Kein E-Paper, kein TRMNL. Nicht im Umfang: E-Paper/TRMNL-Ausgabe der Etage, Treppe/Aufzug, mehrere Häuser auf einem Display."

## Abgrenzung

- Das Etagen-Display ist **kein** E-Paper-Display. Die E-Ink-Einschränkungen aus Feature 026 (2/4 Graustufen, Bildgröße, serverseitig gerendertes Bild, TRMNL-Protokoll, 15-Minuten-Aktualisierung) gelten hier **nicht**.
- Es darf Farbe (nur aus den Design-Tokens), Uhrzeit, Datum, einen „Stand“-Hinweis und eine Jetzt-Marke zeigen. Die Entscheidung „keine Uhrzeit“ aus 026 gilt nur für das Türschild auf E-Ink.
- Das Board „Etagenanzeige“ des Design-Canvas sieht **keinen QR-Code** vor; es gibt deshalb keinen QR-Code auf dem Etagen-Display (siehe Annahmen).
- Die Richtungs- und Wegangaben des Boards (Pfeil, Richtung, Entfernung, Laufzeit) sind **im Umfang**. Sie beruhen auf dem Standort des Displays auf der Karte, dem Wegenetz (023) und der Routenberechnung (024), die wiederverwendet und nicht neu gebaut werden.
- **Bestandsschutz**: Karten, Raummarkierungen, Verbindungspunkte (Treppen/Aufzüge), Wegenetz, Maßstab und Anbindungen sind bereits angelegt und bleiben bei Einführung und Nutzung dieses Features unverändert (siehe FR-040 bis FR-044).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Alle Räume einer Etage auf einen Blick (Priority: P1)

Als Besucherin oder Besucher im Flur einer Etage sehe ich auf dem Bildschirm alle Räume dieser Etage mit ihrem aktuellen Zustand (frei oder belegt), dem Titel der laufenden Veranstaltung und dem Titel der nächsten Veranstaltung, damit ich in Sekunden den richtigen Raum finde, ohne etwas bedienen zu müssen.

**Why this priority**: Das ist der Kern des Features. Ohne die Übersicht gibt es keinen Nutzen.

**Independent Test**: Eine Etage mit mehreren Räumen (belegt, frei, ohne weitere Veranstaltung) öffnen und prüfen, dass jede Zeile Raum, Zustand, laufenden und nächsten Titel korrekt zeigt und mit dem Board übereinstimmt.

**Acceptance Scenarios**:

1. **Given** eine Etage mit Räumen, **When** die Anzeige geöffnet wird, **Then** zeigt sie Haus und Stockwerk als Kopf, Uhrzeit und Datum, und je Raum eine Zeile mit Richtungspfeil und Richtungswort samt Entfernung und Laufzeit (Spalte „WEG · ENTFERNUNG · LAUFZEIT“, siehe Geschichte 3), Raumname, Zustand „belegt/frei“, Titel der laufenden Veranstaltung samt Zeitraum (Spalte „JETZT“) und Titel der nächsten Veranstaltung samt Zeitraum (Spalte „ALS NÄCHSTES“).
2. **Given** ein Raum ohne laufende Veranstaltung, **When** die Zeile angezeigt wird, **Then** steht dort „frei“ (und nicht eine leere Zelle).
3. **Given** ein Raum ohne weitere Veranstaltung am heutigen Tag, **When** die Zeile angezeigt wird, **Then** steht dort „heute keine weitere Veranstaltung“.
4. **Given** belegt und frei, **When** eine Person die Zeile liest, **Then** sind beide Zustände nicht nur an der Farbe, sondern auch an einer zweiten Markierung (Muster/Form/Text) unterscheidbar.
5. **Given** beliebige Reservierungen, **When** die Anzeige gezeigt wird, **Then** erscheinen nur Veranstaltungstitel und Zeiten, niemals Personennamen, Notizen, Geräte, Bedienelemente oder Rückverweise.
6. **Given** Räume anderer Etagen oder Häuser, **When** die Anzeige einer Etage gezeigt wird, **Then** taucht kein Raum, Titel oder Hinweis dieser anderen Etagen auf.

---

### User Story 2 - Mehrere Seiten, wenn die Etage nicht auf einen Bildschirm passt (Priority: P1)

Als Besucherin oder Besucher sehe ich bei einer Etage mit vielen Räumen nacheinander mehrere Seiten, die automatisch wechseln und jeweils angeben, welche Seite gerade gezeigt wird („Seite 2 von 3“), damit ich auch bei vielen Räumen alle Einträge lesen kann, ohne den Bildschirm zu bedienen.

**Why this priority**: Etagen mit vielen Räumen sind der Normalfall; ohne Seitenwechsel wären Einträge abgeschnitten.

**Independent Test**: Eine Etage mit mehr Räumen, als auf eine Seite passen, öffnen; prüfen, dass jede Seite lesbar ist, alle Räume genau einmal vorkommen, die Seiten im Kreis wechseln und die Seitenzahl stimmt.

**Acceptance Scenarios**:

1. **Given** mehr Räume, als auf eine Seite passen, **When** die Anzeige läuft, **Then** werden die Räume auf gleichmäßig gefüllte Seiten verteilt, jeder Raum kommt in genau einer Seite vor, und die Seiten wechseln automatisch im Kreis (nach der letzten Seite folgt die erste).
2. **Given** mehrere Seiten, **When** eine Seite angezeigt wird, **Then** steht sichtbar „Seite n von m“.
3. **Given** alle Räume passen auf eine Seite, **When** die Anzeige läuft, **Then** wechselt nichts, und es erscheint keine Seitenangabe.
4. **Given** Einstellung „Verringerte Bewegung“ des Geräts, **When** die Seite wechselt, **Then** erfolgt der Wechsel hart ohne Überblendanimation.
5. **Given** die Reihenfolge der Räume, **When** die Anzeige mehrfach geladen wird, **Then** ist die Reihenfolge stets gleich: nach Raumname „natürlich“ sortiert (A.2 vor A.10).
6. **Given** ein sehr langer Veranstaltungstitel, **When** die Zeile angezeigt wird, **Then** wird der Titel abgekürzt („…“) oder umbrochen, ohne dass die Zeilenhöhe oder das Layout der Seite bricht.
7. **Given** die Größe des Bildschirms (Monitor bis Tablet), **When** die Anzeige geöffnet wird, **Then** richtet sich die Zahl der Räume pro Seite nach der verfügbaren Höhe, sodass kein Eintrag angeschnitten wird.

---

### User Story 3 - Wohin gehe ich? Richtung, Entfernung und Laufzeit je Raum (Priority: P1)

Als Besucherin vor dem Display sehe ich zu jedem Raum einen Richtungspfeil mit Richtungswort („links“, „vorne rechts“, „hinter Ihnen“), die Entfernung in Metern und die ungefähre Laufzeit, gerechnet von dem Punkt, an dem das Display hängt, damit ich ohne Suchen in die richtige Richtung losgehe.

**Why this priority**: Vom Auftraggeber als sehr wichtig eingestuft; es unterscheidet die Etagenanzeige von einer reinen Liste.

**Independent Test**: Ein Display an bekanntem Punkt der Karte platzieren und anbinden, die angezeigten Richtungen, Entfernungen und Zeiten gegen die Routenberechnung (024) für dieselben Räume vergleichen.

**Acceptance Scenarios**:

1. **Given** ein platziertes und an das Wegenetz angebundenes Display, **When** die Anzeige gezeigt wird, **Then** zeigt jede Zeile einen Richtungspfeil, ein Richtungswort, die Entfernung in Metern und die Laufzeit (z. B. „14 m · ca. 15 Sek.“), gerechnet entlang des kürzesten Weges über das Wegenetz.
2. **Given** eine Person, die vor dem Display steht und es ansieht, **When** die Richtung eines Raums bestimmt wird, **Then** gilt die Blickrichtung zum Display als „geradeaus“; die Richtung ergibt sich aus dem ersten Wegschritt des kürzesten Weges zum Raum und wird in acht Sektoren ausgedrückt: geradeaus, vorne rechts, rechts, hinten rechts, hinter Ihnen, hinten links, links, vorne links.
3. **Given** das Display wird auf der Karte verschoben oder neu angebunden, **When** die Anzeige das nächste Mal Daten holt, **Then** zeigen alle Richtungen, Entfernungen und Laufzeiten die neue Lage.
4. **Given** ein Raum, der nicht angebunden ist, auf einer Karte ohne Maßstab liegt oder nicht im selben Teil des Wegenetzes wie das Display, **When** seine Zeile gezeigt wird, **Then** zeigt die Zeile keine erfundene Angabe, sondern einen neutralen Strich in der Wegspalte; der Raum bleibt in der Liste.
5. **Given** ein Display ohne Standort oder ohne Anbindung an das Wegenetz, **When** die Anzeige gezeigt wird, **Then** erscheint die Anzeige trotzdem vollständig, nur ohne die Wegspalte (die übrigen Spalten rücken auf), und Administratoren sehen beim Display den Hinweis, warum (z. B. „Standort fehlt“).
6. **Given** die Räume der Etage, **When** die Anzeige läuft, **Then** werden Treppen und Aufzüge nicht als Zeilen gezeigt (nicht im Umfang), und es werden nur Räume derselben Etage gezeigt.
7. **Given** dieselbe Strecke, **When** die Angabe gezeigt wird, **Then** stimmen Meter und Laufzeit mit den Werten der Routenberechnung (024) überein (gleiche Gehgeschwindigkeit, gleiche Rundung).

---

### User Story 4 - Display auf der Karte platzieren und anbinden (Priority: P1)

Als Administrator lege ich ein Etagen-Display mit Namen für eine Etage an, setze es auf der Karte dieser Etage an die Stelle, an der es hängt, und binde es an das Wegenetz an, damit die Richtungen und Wege stimmen. Dabei bleibt alles, was auf der Karte schon angelegt ist, unverändert.

**Why this priority**: Voraussetzung für Geschichte 3; ohne Standort keine Richtungen.

**Independent Test**: Auf einer Karte mit bestehenden Raummarkierungen, Verbindungspunkten, Wegen und Maßstab ein Display platzieren und anbinden; danach prüfen, dass alle bisherigen Daten der Karte unverändert sind und das Display als eigene, zuschaltbare Markierung sichtbar ist.

**Acceptance Scenarios**:

1. **Given** ein Administrator und eine Etage mit Karte, **When** er ein Etagen-Display anlegt, **Then** kann er einen Namen vergeben (z. B. „Aufzugsflur“); die Etage kann mehrere Displays haben.
2. **Given** ein Display ohne Standort, **When** der Administrator es auf der Karte setzt (Klick auf die Karte), **Then** erscheint es als eigene Markierung mit eigenem, von Räumen und Treppen/Aufzügen unterscheidbarem Symbol und seinem Namen; die Lage bleibt bei jedem Zoom und jeder Bildschirmgröße richtig (relativ zur Karte).
3. **Given** ein platziertes Display, **When** der Administrator es an das Wegenetz anbindet (an einen Wegpunkt oder einen Punkt auf einem Weg), **Then** wird die Anbindung gespeichert; ein Display hat höchstens eine Anbindung.
4. **Given** ein platziertes Display, **When** der Administrator es verschiebt oder entfernt, **Then** ändert sich nur das Display; Räume, Treppen/Aufzüge, Wegpunkte, Wege und Maßstab bleiben unberührt (Ausnahme: ein beim Anbinden auf einem Weg neu eingefügter Wegpunkt teilt diesen Weg in zwei, wie bei Räumen).
5. **Given** die Karte mit der Überlagerung „Wegenetz“, **When** Displays angezeigt werden, **Then** lassen sie sich ein- und ausblenden, ohne die bestehende Darstellung von Raummarkierungen, Verbindungen und Wegen zu stören.
6. **Given** ein Benutzer ohne Administratorrecht, **When** er die Karte öffnet, **Then** sieht er die Displays nur lesend und kann sie nicht anlegen, setzen oder ändern.
7. **Given** die Prüfliste der Karte („nicht angebundene Räume/Punkte“, „getrennte Netzteile“), **When** ein Display platziert, aber nicht angebunden ist, **Then** erscheint es dort als Hinweis.

---

### User Story 5 - Dauerbetrieb im Kiosk: aktuell bleiben und Ausfälle überstehen (Priority: P1)

Als Betreiberin eines Kiosk-Bildschirms will ich, dass die Anzeige tagelang ohne Eingriff läuft, die Daten regelmäßig aktualisiert, die Uhrzeit korrekt zeigt und bei einem Netzausfall nicht leer oder kaputt wird.

**Why this priority**: Ein Dauerdisplay mit veralteten oder verschwundenen Daten ist schlimmer als keines.

**Independent Test**: Anzeige laufen lassen, eine Reservierung ändern und prüfen, dass die Änderung innerhalb einer Minute erscheint, ohne dass die gezeigte Seite zur ersten zurückspringt; dann das Netz trennen und prüfen, dass die letzten Daten sichtbar bleiben und ein dezenter Hinweis erscheint; Netz wieder verbinden und prüfen, dass der Hinweis verschwindet.

**Acceptance Scenarios**:

1. **Given** die laufende Anzeige, **When** sich eine Reservierung der Etage ändert, **Then** zeigt die Anzeige die Änderung spätestens nach etwa einer Minute, ohne dass die aktuell gezeigte Seite zurückgesetzt wird.
2. **Given** die laufende Anzeige, **When** Zeit vergeht, **Then** zeigt sie die Uhrzeit sekundengenau korrekt, ohne dafür Daten abzurufen.
3. **Given** ein Netz- oder Serverfehler beim Aktualisieren, **When** die Anzeige läuft, **Then** bleiben die zuletzt erhaltenen Daten sichtbar, und ein dezenter Hinweis „Verbindung unterbrochen“ erscheint; nach dem nächsten erfolgreichen Abruf verschwindet er.
4. **Given** die Anzeige ist aktiv, **When** Daten zuletzt erfolgreich geholt wurden, **Then** zeigt ein „Stand“-Hinweis die Uhrzeit des letzten erfolgreichen Abrufs.
5. **Given** ein Raum, dessen Veranstaltung gerade begonnen oder geendet hat, **When** die Uhrzeit die Grenze überschreitet, **Then** zeigt die Anzeige spätestens beim nächsten Abruf den neuen Zustand (laufend wird frei, nächste wird laufend).
6. **Given** die Anzeige hat Daten, **When** die Verbindung länger unterbrochen bleibt, **Then** wird deutlich erkennbar, dass die Daten veraltet sind (Hinweis bleibt, „Stand“ zeigt die alte Uhrzeit), statt dass falsche Zustände unauffällig weiterlaufen.

---

### User Story 6 - Token für ein Etagen-Display anlegen, drehen, widerrufen (Priority: P1)

Als Administrator lege ich für ein Etagen-Display einen Anzeige-Token an, erhalte daraus eine Adresse für den Kiosk-Browser, kann den Token erneuern oder widerrufen, damit die Anzeige ohne Anmeldung läuft und nur die Daten der Etage dieses Displays erhält.

**Why this priority**: Ohne Token läuft die Anzeige nicht; ohne Eingrenzung auf die Etage wäre sie ein Datenleck.

**Independent Test**: Als Administrator einen Token für ein Display anlegen, Adresse öffnen und die Etage sehen; Token widerrufen und prüfen, dass die Anzeige „nicht berechtigt“ zeigt; Token eines Displays für eine andere Etage verwenden und prüfen, dass nichts preisgegeben wird.

**Acceptance Scenarios**:

1. **Given** ein Administrator, **When** er für ein Display einen Token anlegt, **Then** wird der Token genau einmal im Klartext (als vollständige Adresse) gezeigt, danach nur ein Hinweis (maskiert) mit Erstellzeit.
2. **Given** ein aktiver Etagen-Token, **When** er in der Adresse im Fragment (`/display/floor#token=…`) steht, **Then** zeigt die Seite die Etage; der Token wird weder an die Seite des Servers noch in Protokollen sichtbar als Teil der Adresse übertragen.
3. **Given** ein aktiver Token, **When** der Administrator ihn erneuert, **Then** ist der alte sofort ungültig und der neue wird einmalig gezeigt.
4. **Given** ein aktiver Token, **When** der Administrator ihn widerruft, **Then** erhält die Anzeige beim nächsten Abruf keine Daten mehr und zeigt statt veralteter Daten einen klaren Hinweis „nicht berechtigt“.
5. **Given** ein Token eines Displays auf Etage E1, **When** er für Daten einer anderen Etage verwendet wird (auf beliebigem Weg), **Then** wird abgelehnt und nichts über die andere Etage verraten.
6. **Given** ein ungültiger, fehlender, widerrufener oder abgelaufener Token, **When** Daten angefordert werden, **Then** ist die Ablehnung immer dieselbe einheitliche Antwort (kein Unterschied, der Rückschlüsse auf existierende Tokens erlaubt).
7. **Given** zu viele fehlerhafte Anfragen von einer Quelle, **When** weitere folgen, **Then** werden sie begrenzt (wie bei den Raum-Tokens).
8. **Given** ein Benutzer ohne Administratorrecht, **When** er Etagen-Tokens verwalten will, **Then** wird der Zugriff verweigert.

---

### User Story 7 - Gut lesbar aus der Entfernung (Priority: P2)

Als Person im Flur will ich Raum, Zustand und Titel aus einigen Metern Abstand lesen können, auch bei Gegenlicht oder schwacher Sehkraft.

**Why this priority**: Wichtig für den Nutzen, aber auf den Kern (P1) aufbauend.

**Independent Test**: Anzeige auf einem Monitor (1920×1080) und einem Tablet öffnen; Kontrast und Schriftgrößen prüfen; automatisierte Kontrast- und Design-Token-Regeln laufen grün.

**Acceptance Scenarios**:

1. **Given** die Anzeige, **When** Text dargestellt wird, **Then** erfüllt jede Text-/Hintergrund-Kombination mindestens das Kontrastverhältnis 4,5 : 1 (große Schrift 3 : 1), und Raumnamen sowie Titel sind in großer, gut lesbarer Schrift gesetzt.
2. **Given** alle Farben, **When** die Gestaltung geprüft wird, **Then** stammen sie ausschließlich aus den Design-Tokens, keine rohen Farbwerte.
3. **Given** die Anzeige, **When** sie bedient werden soll, **Then** gibt es keine Bedienelemente (kein Klick, keine Navigation, keine Links), weil sie ein reines Anzeigegerät ist.

---

### User Story 8 - Einrichtung dokumentieren (Priority: P2)

Als Administrator will ich eine kurze deutsche Anleitung, die zeigt, wie ich den Token anlege, die Adresse im Kiosk-Browser öffne und Fehler eingrenze.

**Why this priority**: Betriebsnotwendig, aber nach dem Funktionskern.

**Independent Test**: Eine Person, die das Feature nicht kennt, richtet anhand der Anleitung ein Display ein.

**Acceptance Scenarios**:

1. **Given** die Anleitung, **When** sie gelesen wird, **Then** erklärt sie auf Deutsch: Display anlegen, auf der Karte platzieren und anbinden, Token anlegen, Adresse im Kiosk-Browser öffnen, Seitenwechsel-Dauer einstellen, typische Fehler (nicht berechtigt, Verbindung unterbrochen, leere Etage, fehlende Wegangaben, weiße Seite hinter dem Verteiler).
2. **Given** die Übergabe-Dokumentation für Compose/AWS, **When** dieses Feature betrachtet wird, **Then** steht dort entweder die nötige Ergänzung oder ausdrücklich „keine Änderung“.

---

### Edge Cases

- Display liegt direkt auf seinem Anbindungspunkt (keine Blickrichtung bestimmbar): Wegangaben entfallen mit Hinweis für Administratoren, die Anzeige läuft weiter.
- Karte der Etage wird gelöscht oder das Kartenbild ersetzt: Standort/Anbindung des Displays folgen denselben Regeln wie bei Räumen (Lage relativ zur Karte bleibt; bei Löschung der Karte wird nur das Display „unplatziert“); das Display selbst und sein Token bleiben erhalten.
- Wegenetz wird geändert (Wegpunkt gelöscht, Maßstab geändert): Anbindung entfällt wie bei Räumen; die Anzeige zeigt beim nächsten Abruf entsprechend keine oder neue Wegangaben.
- Mehrere Displays auf einer Etage: jedes rechnet von seinem eigenen Standort, jedes hat seinen eigenen Token.
- Etage ohne Räume: Anzeige zeigt einen klaren Hinweis „Auf dieser Etage sind keine Räume eingetragen“ und kein leeres Raster.
- Genau so viele Räume wie auf eine Seite passen: eine Seite, kein Wechsel.
- Die Raumanzahl ändert sich zwischen zwei Abrufen (Raum kommt hinzu oder fällt weg): Seitenzahl wird angepasst; war die gezeigte Seite nicht mehr vorhanden, wird auf eine gültige Seite gesprungen, sonst bleibt die Seite unverändert.
- Bildschirmgröße ändert sich (Drehen des Tablets, Fenstergröße): Seiteneinteilung wird neu berechnet, ohne Fehler.
- Raum ohne Titel einer Veranstaltung (Titel nicht gesetzt): Zeile zeigt „belegt“ ohne erfundenen Titel (Verhalten wie bei 022/026).
- Zwei Veranstaltungen überlappen: die laufende Veranstaltung ist eindeutig bestimmt (wie beim Türschild).
- Veranstaltungen über Mitternacht oder mehrtägig: zeigen nur das Relevante für heute, ohne falsche Zeitangaben.
- Zeitzonen-/Sommerzeitwechsel: Uhrzeit und Zustände bleiben korrekt.
- Token fehlt im Fragment oder ist leer: die Anzeige zeigt „nicht berechtigt“ mit einer Kurzanleitung, aber keine Daten.
- Token wird widerrufen, während die Anzeige läuft: nach spätestens einer Minute zeigt sie „nicht berechtigt“ und entfernt die zuletzt gezeigten Daten (kein Weiterzeigen veralteter Daten über unbegrenzte Zeit).
- Seite wird sehr lange offen gelassen (Tage): keine Speicher- oder Zeitverschiebungsprobleme, Seitenwechsel läuft weiter.
- Sehr viele Räume (z. B. 40): Seiten bleiben lesbar, Wechsel erfolgt im Kreis.
- Eingestellte Wechselzeit außerhalb eines sinnvollen Bereichs: es gilt ein Standardwert bzw. die Grenze des Bereichs.

## Requirements *(mandatory)*

### Functional Requirements

**Daten und Token**

- **FR-001**: Das System MUSS für einen gültigen Display-Token die Daten der Etage dieses Displays (Haus + Stockwerk) in einer einheitlichen, nur lesenden Form liefern: Haus, Stockwerk, Serverzeit/Stand, und je Raum Name, Zustand, laufende Veranstaltung (Titel, Zeitraum), nächste Veranstaltung (Titel, Zeitraum) sowie die Wegangabe (Richtung, Entfernung in Metern, Laufzeit) oder den Grund ihres Fehlens.
- **FR-002**: Die Daten MÜSSEN ausschließlich Veranstaltungstitel und Zeiten enthalten; niemals Personennamen, Notizen, Geräte oder Angaben zu anderen Etagen/Häusern (auch keine Wegangaben zu Räumen anderer Etagen).
- **FR-003**: Das System MUSS Etagen-Displays mit Anzeige-Token verwalten: anlegen, umbenennen, löschen, Token anlegen, erneuern (rotieren), widerrufen; der Klartext-Token wird nur einmal bei Anlage oder Erneuerung gezeigt; danach nur Hinweis (maskiert) und Zeitpunkte. Ein Display hat höchstens einen aktiven Token.
- **FR-004**: Das System DARF Tokens nicht im Klartext speichern (nur ein nicht umkehrbarer Hash) und MUSS sie aus Protokollen heraushalten.
- **FR-005**: Ein Display-Token MUSS ausschließlich die Daten der Etage seines Displays freigeben; er darf keine Daten einer anderen Etage, eines einzelnen Raums (Türschild) oder irgendeine andere Funktion freigeben; umgekehrt dürfen Raum-Tokens aus Feature 026 keine Etagendaten freigeben.
- **FR-006**: Alle Ablehnungen (fehlender, ungültiger, widerrufener, erneuerter Token) MÜSSEN dieselbe einheitliche Antwort liefern.
- **FR-007**: Anfragen mit ungültigem Token MÜSSEN wie bei den Raum-Tokens ratenbegrenzt werden (derselbe Mechanismus).
- **FR-008**: Nur Administratoren dürfen Etagen-Displays, ihre Tokens, ihre Karten-Standorte und Anbindungen verwalten; alle anderen werden abgewiesen. Neue öffentliche (unangemeldete) Zugriffswege dürfen nur entstehen, soweit für die Anzeige nötig, und MÜSSEN in der Autorisierungsmatrix des Projekts stehen.

**Standort, Anbindung und Wegangaben**

- **FR-009**: Administratoren MÜSSEN ein Etagen-Display auf der Karte seiner Etage platzieren, verschieben und entfernen können; die Lage wird relativ zur Karte gespeichert (wie bei Räumen) und ist bei jedem Zoom und jeder Bildschirmgröße richtig.
- **FR-010**: Administratoren MÜSSEN ein platziertes Display an das Wegenetz anbinden können (an einen Wegpunkt oder einen Punkt auf einem Weg, der dabei zum Wegpunkt wird); ein Display hat höchstens eine Anbindung; die Anbindung entfällt, wenn das Display entfernt wird oder der Wegpunkt gelöscht wird.
- **FR-011**: Das System MUSS die Wegangabe je Raum aus dem kürzesten Weg über das Wegenetz vom Anbindungspunkt des Displays zum Anbindungspunkt des Raums ableiten, mit denselben Regeln, Gehgeschwindigkeit und Rundungen wie die Routenberechnung aus 024; ohne Treppen und Aufzüge (nur Räume derselben Etage).
- **FR-012**: Das System MUSS die Richtung aus dem ersten Wegschritt des kürzesten Weges im Verhältnis zur Blickrichtung zum Display bestimmen (Blickrichtung = vom Anbindungspunkt zur Markierung des Displays auf der Karte) und in acht Sektoren ausdrücken: geradeaus, vorne rechts, rechts, hinten rechts, hinter Ihnen, hinten links, links, vorne links, jeweils mit Pfeil und Richtungswort.
- **FR-013**: Das System DARF für nicht angebundene Räume, Karten ohne Maßstab, getrennte Teile des Wegenetzes oder fehlende Blickrichtung keine Wegangabe erfinden; die Zeile des Raums bleibt erhalten und zeigt dort einen neutralen Strich; Administratoren sehen beim Display den konkreten Grund.
- **FR-014**: Ohne Standort oder Anbindung des Displays MUSS die Anzeige weiter vollständig funktionieren, ohne Wegspalte, und Administratoren MÜSSEN den Grund beim Display sehen („Standort fehlt“, „nicht angebunden“, „Blickrichtung nicht bestimmbar“, „Maßstab fehlt“).
- **FR-015**: Displays MÜSSEN auf der Karte als eigene, von Räumen und Verbindungspunkten unterscheidbare Markierung mit Namen erscheinen, ein- und ausblendbar, ohne die bestehende Darstellung zu stören; für alle angemeldeten Nutzer lesbar, nur Administratoren dürfen ändern.
- **FR-016**: Die Prüfliste der Karte MUSS platzierte, aber nicht angebundene Displays als Hinweis führen.

**Anzeige**

- **FR-017**: Es MUSS eine Webseite „Etagen-Display“ geben, die den Token aus dem Fragment der Adresse liest (`/display/floor#token=…`), die Daten über eine Kopfzeilen-Authentifizierung abruft und keine Anmeldung des Benutzers voraussetzt.
- **FR-018**: Die Seite MUSS dem Board „Etagenanzeige“ des Design-Canvas „Raumlotse Designsystem“ folgen: Kopf mit Haus und Stockwerk (links), Uhrzeit und Datum (rechts), Spaltenüberschriften WEG · ENTFERNUNG · LAUFZEIT, RAUM, JETZT, ALS NÄCHSTES, je Raum eine Zeile mit Richtungspfeil, Richtungswort, Entfernung und Laufzeit, Raumname, Zustandsmarke, laufender und nächster Veranstaltung; ohne Treppe/Aufzug-Zeilen.
- **FR-019**: Die Seite MUSS Uhrzeit und Datum lokal im Browser fortschreiben (ohne Datenabruf), einen „Stand“-Hinweis mit dem Zeitpunkt des letzten erfolgreichen Abrufs zeigen und die laufende Veranstaltung durch eine Jetzt-Marke kennzeichnen.
- **FR-020**: Die Seite MUSS Räume in stabiler Reihenfolge anzeigen: nach Raumname natürlich sortiert.
- **FR-021**: Die Seite MUSS die Räume auf Seiten verteilen, deren Zahl an Räumen pro Seite sich aus der verfügbaren Bildschirmhöhe und einer Mindest-Zeilenhöhe ergibt, sodass keine Zeile angeschnitten wird; passen alle Räume auf eine Seite, gibt es keinen Wechsel und keine Seitenangabe.
- **FR-022**: Bei mehreren Seiten MUSS die Seite automatisch im Kreis wechseln, in einem Intervall von standardmäßig 12 Sekunden (zulässig 5 bis 60 Sekunden, einstellbar über die Adresse), und „Seite n von m“ anzeigen.
- **FR-023**: Bei der Gerätevorgabe „verringerte Bewegung“ MUSS der Seitenwechsel ohne Überblend- oder Bewegungsanimation erfolgen.
- **FR-024**: Die Seite MUSS die Daten regelmäßig (standardmäßig jede Minute) neu abrufen und dabei die aktuell gezeigte Seite NICHT zurücksetzen; ändert sich die Seitenzahl, MUSS auf eine gültige Seite gewechselt werden.
- **FR-025**: Schlägt ein Abruf fehl (Netz, Server, Zeitüberschreitung), MUSS die Seite die zuletzt erhaltenen Daten weiter zeigen und einen dezenten Hinweis „Verbindung unterbrochen“ anzeigen, der beim nächsten Erfolg verschwindet.
- **FR-026**: Antwortet der Server mit „nicht berechtigt“, MUSS die Seite die gezeigten Daten entfernen und einen klaren Hinweis „Nicht berechtigt“ mit einer Kurzanleitung zeigen; die Seite MUSS weiter versuchen (jede Minute), damit sie nach erneuertem Token ohne Eingriff wieder funktioniert, sofern der Token in der Adresse gültig ist.
- **FR-027**: Lange Veranstaltungstitel MÜSSEN abgekürzt („…“) oder umbrochen werden, ohne die Zeilenhöhe der Seite zu verändern; der volle Titel bleibt für Hilfstechnik zugänglich.
- **FR-028**: Der Zustand „belegt/frei“ MUSS durch Farbe und eine zweite Markierung (Muster oder Form und Text) erkennbar sein; Richtungen MÜSSEN durch Pfeil und Wort (nicht nur Pfeil) erkennbar sein.
- **FR-029**: Die Gestaltung MUSS ausschließlich Design-Tokens verwenden; Textkontrast mindestens 4,5 : 1 (große Schrift 3 : 1).
- **FR-030**: Die Seite MUSS ohne Bedienelemente auskommen (keine Links, Schaltflächen, Navigation).
- **FR-031**: Die Seite MUSS auf Hilfstechnik sinnvoll wirken: Seitenüberschrift, Tabellen-/Listenstruktur mit Beschriftung; der Seitenwechsel MUSS die Hilfstechnik nicht fortlaufend unterbrechen.

**Verwaltung, Betrieb, Doku**

- **FR-032**: Die Verwaltung der Etagen-Displays (Anlage, Name, Token, Status der Wegangaben, Sprung zur Karte zum Platzieren) MUSS in der Administration erreichbar sein, mit demselben Bedienmuster wie der Token-Bereich beim Raum (einmalige Anzeige der Adresse, Erneuern, Widerrufen, Hinweis/Status).
- **FR-033**: Die Oberfläche und die Dokumentation MÜSSEN auf Deutsch sein.
- **FR-034**: Für Betrieb hinter dem Verteiler (statische Seite + Programmierschnittstelle unter `/api/*`) MUSS die Route `/display/floor` wie `/display/sign` behandelt werden (Fehlerseite leitet auf die App-Startseite um), und die Kopfzeile `Authorization` MUSS weitergereicht werden; das MUSS in der Dokumentation stehen.
- **FR-035**: Es MUSS eine deutsche Einrichtungsanleitung geben (Display anlegen, auf der Karte platzieren und anbinden, Token anlegen, Adresse im Kiosk-Browser öffnen, Fehlersuche) sowie eine Aussage in der Übergabe-Dokumentation, ob sich für Compose/AWS etwas ändert (oder ausdrücklich „keine Änderung“).
- **FR-036**: Die bestehende Funktion der Raum-Tokens, des Türschilds und der TRMNL-Geräte aus 026 MUSS unverändert funktionieren.

**Bestandsschutz der Karten**

- **FR-040**: Die Einführung des Features MUSS rein ergänzend sein: bestehende Karten, Kartenbilder, Raumplatzierungen, Verbindungen (Treppen/Aufzüge) und deren Punkte, Wegpunkte, Wege, Maßstäbe und Anbindungen MÜSSEN nach der Datenbank-Migration vollständig und unverändert vorhanden sein (gleiche Anzahl, gleiche Werte).
- **FR-041**: Das Anlegen, Platzieren, Verschieben, Anbinden, Entfernen oder Löschen eines Displays DARF keine bestehenden Daten der Karte ändern oder löschen; einzige Ausnahme: das Anbinden an einen Punkt auf einem Weg teilt diesen Weg wie bei Räumen in zwei Wege (dabei bleibt das Wegenetz zusammenhängend und die Länge in Metern erhalten).
- **FR-042**: Das Löschen einer Karte, eines Raums, einer Verbindung oder eines Wegpunkts DARF sich auf Displays nur so auswirken, dass deren Standort bzw. Anbindung entfällt; das Display und sein Token bleiben erhalten.
- **FR-043**: Das Speichern im Karteneditor (Raummarkierungen, Wegenetz, Maßstab) DARF Displays nicht verändern und umgekehrt; gleichzeitiges Bearbeiten verschiedener Datenarten überschreibt sich nicht.
- **FR-044**: Ein Zurückspielen (Rollback) der Migration oder Abschalten des Features MUSS bestehende Kartendaten unberührt lassen; die Dokumentation MUSS vor der Aktualisierung eine Sicherung der Datenbank empfehlen.

### Key Entities *(include if feature involves data)*

- **Etagen-Display**: Ein Anzeigegerät an einer Etage. Eigenschaften: Name, Etage (Haus + Stockwerk), optional Standort auf der Karte der Etage (Markierung), optional Anbindung an das Wegenetz. Eine Etage kann mehrere Displays haben.
- **Display-Token**: Gehört zu genau einem Etagen-Display. Hinweis (maskiert), Erstellzeit, Status (aktiv/widerrufen), Zeitpunkt der letzten Nutzung; höchstens ein aktiver Token pro Display; nur ein Hash wird gespeichert.
- **Display-Standort**: Lage des Displays relativ zur Karte plus Anbindung an einen Wegpunkt; entspricht dem Muster der Raumplatzierung und -anbindung; bestimmt Ausgangspunkt und Blickrichtung für die Wegangaben.
- **Etagen-Daten (Schnappschuss)**: Nur lesende Momentaufnahme: Haus, Stockwerk, Stand, und je Raum Name, Zustand, laufende und nächste Veranstaltung (Titel, Zeitraum), Wegangabe (Richtung, Meter, Laufzeit) oder Grund des Fehlens.
- **Etagen-Seite**: Teilmenge der Räume, die gleichzeitig angezeigt wird; nummeriert „n von m“.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Besucherin findet den Zustand und den laufenden Titel eines bestimmten Raums auf einer Etage mit bis zu 8 Räumen innerhalb von 5 Sekunden, ohne etwas zu bedienen.
- **SC-002**: Bei jeder Etagengröße (1 bis 40 Räume) erscheint jeder Raum in genau einer Seite; jede Seite zeigt vollständig lesbare Zeilen (keine angeschnittenen Einträge) auf Bildschirmen von 1280×720 bis 1920×1080 und im Hoch- und Querformat eines Tablets.
- **SC-003**: Eine Änderung einer Reservierung ist spätestens 70 Sekunden später auf der Anzeige sichtbar, ohne dass die gezeigte Seite zurückspringt.
- **SC-004**: Bei Netzausfall bleiben die letzten Daten sichtbar, und der Hinweis „Verbindung unterbrochen“ erscheint innerhalb von 70 Sekunden; nach Wiederkehr des Netzes verschwindet er innerhalb von 70 Sekunden und die Daten sind wieder aktuell.
- **SC-005**: Die Anzeige läuft mindestens 7 Tage am Stück ohne Eingriff, ohne dass Uhrzeit, Seitenwechsel oder Aktualisierung merklich abweichen oder aussetzen.
- **SC-006**: In 100 % der Tests mit einem Token für eine andere Etage, einem Raum-Token, einem widerrufenen oder fehlenden Token werden keine Daten preisgegeben, und alle Ablehnungen sind in Antwort und Form nicht zu unterscheiden.
- **SC-007**: In 100 % der Stichproben enthalten die Daten und die Anzeige keine Personennamen, Notizen oder Angaben zu anderen Etagen.
- **SC-008**: Ein Administrator kann für ein bereits eingerichtetes Display in unter 2 Minuten einen Token anlegen und die Anzeige im Kiosk-Browser starten.
- **SC-009**: Alle Text-/Hintergrund-Kombinationen erreichen mindestens 4,5 : 1 (große Schrift 3 : 1); die automatisierte Prüfung gegen rohe Farbwerte ist grün.
- **SC-010**: Für jede Zeile mit Wegangabe stimmen Entfernung und Laufzeit mit der Routenberechnung (024) für dieselbe Strecke überein (100 % der geprüften Räume), und die Richtung stimmt bei einem Testgrundriss mit bekannter Lage in allen acht Sektoren.
- **SC-011**: Vor und nach der Migration sowie nach dem Platzieren, Anbinden, Verschieben und Löschen von Displays sind alle bestehenden Kartendaten (Zahl und Werte von Karten, Raummarkierungen, Verbindungspunkten, Wegpunkten, Wegen, Maßstäben, Anbindungen) identisch; Ausnahme ist allein die Teilung eines Weges beim Anbinden auf einem Weg (Gesamtlänge unverändert).
- **SC-012**: Ein Administrator kann ein Display anlegen, auf der Karte setzen, anbinden und seine Adresse erhalten in unter 5 Minuten.

## Assumptions

- **Seitenwechsel-Dauer**: Standard 12 Sekunden, einstellbar über einen Parameter in der Adresse (5–60 Sekunden); eine Einstellung in der Datenbank ist nicht nötig.
- **Aktualisierung**: Standard jede Minute, nicht einstellbar. Der Zeitpunkt der letzten erfolgreichen Aktualisierung wird als „Stand“ gezeigt.
- **Raumanzahl pro Seite**: Ergibt sich aus der Bildschirmhöhe geteilt durch eine feste Mindest-Zeilenhöhe; die Zeilenhöhe bleibt für gute Lesbarkeit aus der Ferne eher groß (mindestens etwa 1/8 der Seitenhöhe bei 1080p).
- **Reihenfolge**: Raumname natürlich sortiert (Ziffern als Zahlen), unabhängig von Kartenlage oder Weg.
- **Titel**: Es werden die öffentlichen Veranstaltungstitel aus Feature 022 verwendet; fehlt ein Titel, zeigt die Zeile „belegt“ ohne erfundenen Titel. Die Veranstaltungsart (Board: „Übung“, „Vorlesung“) gibt es nicht und wird nicht angezeigt; die Unterzeile zeigt nur den Zeitraum.
- **Weg, Entfernung, Laufzeit, Richtungspfeile des Boards**: Im Umfang. Der Standort des Displays wird wie bei Räumen auf der Karte der Etage gesetzt (Feature 012 sah dies vor) und an das Wegenetz (023) angebunden; Routen, Entfernungen (Meter) und Laufzeiten (Gehgeschwindigkeit 1,2 m/s) kommen aus der vorhandenen Routenberechnung (024). Die Blickrichtung ergibt sich wie bei der Tür eines Raums: Man steht am Anbindungspunkt und blickt auf die Markierung des Displays.
- **Pro Display ein Token**: Weil jeder Standort eigene Richtungen hat, gehört der Token zu einem Display (nicht zur Etage). Zwei Bildschirme am selben Ort dürfen sich einen Token teilen; jeder Standort braucht ein eigenes Display.
- **Nicht angebundene Fälle**: Fehlen Standort, Anbindung oder Maßstab, läuft die Anzeige ohne Wegangaben weiter (FR-013/FR-014); das ist ein gewollter Normalfall während der Einrichtung.
- **Bestandsdaten**: Alle Karten, Markierungen und Wege sind bereits angelegt (nicht neu zu erfassen). Die Datenbank-Änderung (V23) fügt nur neue Tabellen hinzu und ändert vorhandene Tabellen und Daten nicht; vorhandene Zeilen werden nicht angefasst. Vor der Aktualisierung wird eine Datenbanksicherung empfohlen.
- **Treppe und Aufzug** (Zeilen des Boards): ausdrücklich nicht im Umfang.
- **QR-Code**: Das Board sieht keinen vor; das Display ist ohnehin nicht zum Scannen gedacht. Es wird kein QR-Code gezeigt und kein Kurzlink benötigt. (Ein künftiger Code würde den bestehenden Kurzlink aus 026 unter `/api/c/<Code>` wiederverwenden.)
- **Zugang**: Der Token liegt im Fragment der Adresse (wird vom Browser nicht an den Server gesendet) und wird von der Seite in einer Kopfzeile übertragen. 
- **Gerät/TRMNL**: Keine Geräte-Zuordnung, keine Anmeldung des Anzeigegeräts. Wo genau die Verwaltung der Etagen-Displays in der Administration liegt (Orte-Seite oder Seite „Displays“), entscheidet der Plan.
- **Voraussetzungen**: Aufbau auf 026 (Display-Token, Anfragebegrenzung, Türschild-Daten, Komponenten des Türschilds) und damit auf 022 (öffentlicher Veranstaltungstitel), auf 012 (Karten, Platzierungen), 023 (Wegenetz, Maßstab, Anbindungen) und 024 (Routenberechnung, Nachbarräume, Richtung); Datenbank-Migration trägt die Nummer V23 (022: V21, 026: V22; der zurückgestellte Stand von 025 bleibt unberührt).
- **Betrieb**: Frontend statisch (S3), API unter `/api/*` hinter CloudFront; die Fehlerseiten-Regel für `/display/floor` und das Weiterreichen der Kopfzeile `Authorization` sind Betriebsvoraussetzungen, in der Dokumentation beschrieben.
- **Nicht im Umfang**: E-Paper-/TRMNL-Ausgabe der Etage, Treppe und Aufzug (weder als Zeilen noch als Routenziel), Wege über Etagen hinweg, mehrere Häuser auf einem Display, Bedienung/Interaktion am Display, Check-in oder Stornierung am Display, barrierefreie Sonderrouten.
