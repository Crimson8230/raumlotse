# Feature Specification: Wegbeschreibung vom Gebäudeeingang zum Raum

**Feature Branch**: `028-entrance-room-directions`

**Created**: 2026-12-03

**Status**: Draft

**Input**: User description: "pro Raum: Weg von Gebäudeeingang zu Raum als Wegbeschreibung inkl. Zeit (evtl. Eingang als Kartenpunkt im Erdgeschoss hinzufügen (nur einer pro Gebäude)). Weg beim jeweiligen Raum anzeigen, in natürlicher Sprache oder via Stichworte."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Wegbeschreibung beim Raum lesen (Priority: P1)

Als Besucherin oder Besucher, die einen Raum zum ersten Mal sucht, möchte ich bei dem Raum eine Wegbeschreibung vom Haupteingang des Gebäudes bis zur Raumtür sehen, inklusive geschätzter Gehzeit, damit ich den Raum ohne Rückfragen finde.

**Why this priority**: Das ist der eigentliche Nutzen der Funktion. Ohne Beschreibung beim Raum hat der Eingangspunkt keinen Wert.

**Independent Test**: Einen Raum öffnen, dessen Gebäude einen Eingang und ein nutzbares Wegenetz hat. Prüfen, dass eine nummerierte Wegbeschreibung mit Gesamtstrecke und Gesamtzeit erscheint.

**Acceptance Scenarios**:

1. **Given** ein Raum in einem Gebäude mit Eingang, Maßstab und zusammenhängendem Wegenetz bis zum Raum, **When** die Raumansicht geöffnet wird, **Then** erscheint ein Abschnitt „Weg vom Eingang“ mit geordneten Schritten, Gesamtstrecke in Metern und geschätzter Gesamtzeit.
2. **Given** der Raum liegt auf einem anderen Stockwerk als der Eingang, **When** die Beschreibung angezeigt wird, **Then** enthält sie einen Schritt für den Stockwerkswechsel mit Art (Treppe oder Aufzug) und Zielstockwerk.
3. **Given** der Weg verläuft über mehrere Abzweigungen, **When** die Beschreibung angezeigt wird, **Then** enthält jeder Schritt eine Richtung (geradeaus, links, rechts) und eine Teilstrecke in Metern.
4. **Given** der letzte Schritt, **When** er angezeigt wird, **Then** nennt er den Raum und auf welcher Seite die Tür liegt, sofern ermittelbar.

---

### User Story 2 - Eingang pro Gebäude festlegen (Priority: P1)

Als Administrator möchte ich im Erdgeschoss-Plan eines Gebäudes einen Eingang als Kartenpunkt setzen, verschieben und entfernen, damit Wegbeschreibungen einen definierten Startpunkt haben.

**Why this priority**: Ohne Eingang gibt es keinen Startpunkt für Story 1.

**Independent Test**: Als Administrator im Erdgeschoss-Plan einen Eingang setzen und an das Wegenetz anbinden; versuchen, einen zweiten für dasselbe Gebäude zu setzen.

**Acceptance Scenarios**:

1. **Given** ein Gebäude ohne Eingang, **When** ein Administrator auf dem Erdgeschoss-Plan einen Eingang setzt, **Then** wird er gespeichert und als eigenes Symbol auf dem Plan angezeigt.
2. **Given** ein Gebäude hat bereits einen Eingang, **When** ein weiterer gesetzt werden soll, **Then** wird das abgelehnt oder der vorhandene verschoben; es gibt nie zwei Eingänge pro Gebäude.
3. **Given** ein Eingang, **When** der Administrator ihn an das Wegenetz anbindet, **Then** dient er als Startpunkt der Routen; ohne Anbindung wird er als „nicht angebunden“ markiert.
4. **Given** ein Stockwerk, das nicht das Erdgeschoss ist, **When** der Administrator einen Eingang setzen will, **Then** ist das nicht möglich.
5. **Given** ein Nicht-Administrator, **When** er Eingänge ändern will, **Then** wird der Zugriff verweigert; Lesen ist für angemeldete Sitzungen erlaubt.

---

### User Story 3 - Barrierefreie Variante (Priority: P2)

Als Person, die keine Treppen nutzen kann, möchte ich die Wegbeschreibung nur über Aufzüge erhalten.

**Why this priority**: Wichtig für Inklusion, aber die Standardbeschreibung ist ohne sie nutzbar.

**Independent Test**: Bei einem Raum auf einem anderen Stockwerk die Option „barrierefrei“ aktivieren und prüfen, dass nur Aufzüge vorkommen oder eine klare Meldung erscheint.

**Acceptance Scenarios**:

1. **Given** Treppe und Aufzug sind verfügbar, **When** „barrierefrei“ gewählt wird, **Then** nutzt die Beschreibung ausschließlich Aufzüge.
2. **Given** kein Aufzugsweg existiert, **When** „barrierefrei“ gewählt wird, **Then** erscheint die Meldung „kein barrierefreier Weg“ statt einer Treppenroute.

---

### Edge Cases

- Gebäude ohne Eingang, Raum ohne Platzierung/Anbindung, Karte ohne Maßstab oder getrenntes Netzteil: Der Abschnitt zeigt eine knappe Begründung („Kein Eingang festgelegt“, „Raum nicht angebunden“, „Maßstab fehlt“, „Kein Weg gefunden“); keine geschätzte Zeit und keine Teilbeschreibung.
- Raum liegt im Erdgeschoss direkt am Eingang: Beschreibung mit einem Schritt, kurze Strecke.
- Eingang wird nach dem Anlegen gelöscht oder das Wegenetz geändert: Beschreibung passt sich beim nächsten Aufruf an; es bleiben keine veralteten Angaben stehen.
- Raum befindet sich in einem anderen Gebäude als der Eingang: nicht relevant, es zählt immer der Eingang des Gebäudes des Raumes.
- Wegeabschnitte ohne eindeutige Richtung (z. B. Kreuzung mit mehr als drei Abzweigungen): Es wird die nächstliegende Richtung genannt, die Strecke bleibt korrekt.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Das System MUSS pro Gebäude höchstens einen Eingang als Kartenpunkt auf dem Plan des Erdgeschosses zulassen.
- **FR-002**: Administratoren MÜSSEN den Eingang setzen, verschieben und entfernen können; die Position bleibt bei jedem Zoom und jeder Bildschirmgröße korrekt.
- **FR-003**: Das System MUSS das Setzen eines Eingangs auf Stockwerken, die nicht Erdgeschoss sind, ablehnen.
- **FR-004**: Administratoren MÜSSEN den Eingang an das Wegenetz anbinden können; ohne Anbindung MUSS er als „nicht angebunden“ gekennzeichnet sein.
- **FR-005**: Das System MUSS den Eingang auf dem Plan als eigenes, von Räumen und Stockwerksverbindungen unterscheidbares Symbol darstellen.
- **FR-006**: Das System MUSS bei jedem Raum eine Wegbeschreibung vom Eingang seines Gebäudes zum Raum anzeigen, sofern Eingang, Raumanbindung, Maßstab und Wegverbindung vorhanden sind.
- **FR-007**: Die Wegbeschreibung MUSS als geordnete Schrittliste mit kurzen Sätzen oder Stichworten erscheinen; jeder Schritt MUSS Richtung und Teilstrecke in Metern enthalten.
- **FR-008**: Die Wegbeschreibung MUSS Stockwerkswechsel als eigenen Schritt mit Art (Treppe/Aufzug) und Zielstockwerk enthalten.
- **FR-009**: Die Wegbeschreibung MUSS Gesamtstrecke in Metern und geschätzte Gesamtzeit ausweisen; Zeit und Strecke MÜSSEN mit der Routenberechnung des bestehenden Routings (Feature 024) übereinstimmen.
- **FR-010**: Das System MUSS den Weg über die kürzeste Route (Strecke plus Stockwerkswechsel-Kosten) ermitteln.
- **FR-011**: Das System MUSS eine Option „barrierefrei“ anbieten, die nur Aufzüge zulässt, und bei fehlendem Weg „kein barrierefreier Weg“ melden.
- **FR-012**: Wenn keine Beschreibung möglich ist, MUSS das System den konkreten Grund anzeigen (kein Eingang, Eingang nicht angebunden, Raum nicht angebunden, Maßstab fehlt, kein Weg) und keine Schätzung anzeigen.
- **FR-013**: Eingänge dürfen nur Administratoren ändern; alle angemeldeten Sitzungen (inklusive Anzeigen) haben Lesezugriff; nicht angemeldete Anfragen werden verweigert.
- **FR-014**: Das System MUSS beim Löschen eines Eingangs, Gebäudes oder Stockwerks keine verwaisten Eingänge oder Anbindungen zurücklassen.
- **FR-015**: Texte der Beschreibung MÜSSEN deutsch sein und der bestehenden Sprachführung der Anwendung folgen.

### Key Entities *(include if feature involves data)*

- **Eingang**: Kartenpunkt am Erdgeschoss eines Gebäudes; höchstens einer pro Gebäude; hat Position auf dem Plan und optional eine Anbindung an das Wegenetz.
- **Wegbeschreibung**: Abgeleitetes Ergebnis für einen Raum; besteht aus geordneten Schritten (Richtung, Teilstrecke, ggf. Stockwerkswechsel), Gesamtstrecke und Gesamtzeit. Wird nicht gespeichert.
- **Raum, Stockwerk, Gebäude, Wegenetz**: Bestehende Konzepte aus den Features 012, 023 und 024; werden gelesen, nicht verändert.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Eine Besucherin findet einen ihr unbekannten Raum allein anhand der Beschreibung vom Eingang aus in mindestens 90 % der Testläufe ohne Rückfrage.
- **SC-002**: Die Wegbeschreibung erscheint beim Öffnen eines Raums ohne spürbare Wartezeit (unter 2 Sekunden).
- **SC-003**: Ein Administrator setzt und bindet den Eingang eines Gebäudes in unter 2 Minuten an.
- **SC-004**: Für 100 % der Räume ohne mögliche Beschreibung wird ein konkreter Grund statt einer leeren Fläche oder falscher Schätzung angezeigt.
- **SC-005**: In der barrierefreien Variante enthält keine Beschreibung einen Treppenschritt.

## Assumptions

- Das Feature baut auf 012 (Karten, Platzierungen, Stockwerke/Verbindungen), 023 (Wegenetz, Maßstab, Anbindungen) und 024 (Routing, Gehzeit, Richtungen) auf; deren Berechnung wird wiederverwendet.
- Ein Gebäude hat genau einen Eingang; mehrere Eingänge, Nebeneingänge und Türen mit mehreren Zugängen sind nicht Teil dieses Features.
- Das Erdgeschoss ist das unterste Stockwerk des Gebäudes, wie bereits in 024 festgelegt.
- Gehgeschwindigkeit und Stockwerkswechsel-Kosten entsprechen den Standardwerten aus 024.
- Die Beschreibung wird aus dem Wegenetz automatisch erzeugt; manuell formulierte Texte und Fotos sind nicht Teil dieses Features.
- Die Beschreibung erscheint in der Raumansicht; Türschild und Etagendisplay bleiben unverändert.
- Mehrsprachigkeit ist nicht erforderlich; die Oberfläche ist deutschsprachig.
