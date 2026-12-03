# Eingang festlegen und Wegbeschreibung vom Eingang (Feature 028)

In der Raumansicht steht der Abschnitt **„Wegbeschreibung“** (oben im Raum, unter Gebäude und Stockwerk): Schritte vom Haupteingang des Gebäudes bis zur Raumtür, mit Strecke in Metern und geschätzter Gehzeit. Damit das funktioniert, braucht jedes Gebäude **einen Eingang** auf der Karte des Erdgeschosses.

## Voraussetzungen

- Die Migration `V24` ist eingespielt (legt nur die neue Tabelle `building_entrance` an, bestehende Daten bleiben unverändert).
- Ein Administratorkonto mit dem Recht, Karten zu pflegen.
- Die Karten der Etagen haben ein Wegenetz mit **Referenzstrecke** (Maßstab), die Räume sind am Wegenetz angebunden, Treppen und Aufzüge sind angebunden (Features 023/024).

## Eingang setzen

1. **Administration → Karten bearbeiten**, Karte des **Erdgeschosses** öffnen (die unterste Etage des Gebäudes).
2. Im Abschnitt **Gebäudeeingang** „Eingang anzeigen“ einschalten, **Eingang setzen** wählen und auf die Karte klicken, wo man das Gebäude betritt. Mit **Eingang verschieben** lässt sich die Stelle ändern; eine vorhandene Anbindung bleibt dabei erhalten.
3. **Wegenetz anzeigen** einschalten, **Eingang anbinden** wählen und auf den **Wegpunkt** klicken, an dem der Weg vom Eingang beginnt (am besten ein Punkt unmittelbar hinter der Tür).
4. Ohne Anbindung steht im Panel „nicht am Wegenetz angebunden“, und die Räume zeigen „Der Eingang ist nicht an das Wegenetz angebunden.“

Regeln:

- **Ein Eingang pro Gebäude.** Ein zweiter Eingang wird abgelehnt (der vorhandene lässt sich verschieben oder entfernen).
- **Nur im Erdgeschoss.** Auf anderen Etagen lehnt das System das Setzen ab. Wird die Reihenfolge der Etagen später so geändert, dass der Eingang nicht mehr im Erdgeschoss liegt, bleibt er gespeichert, wird aber nicht mehr verwendet („Kein Eingang festgelegt“), bis er wieder im Erdgeschoss liegt.
- Der Eingang ist eine eigene, zuschaltbare Ebene. Karten, Raummarker, Verbindungen und Wege bleiben unverändert.

## Was die Besucher sehen

- Schritte wie „Gehen Sie 25 m geradeaus.“, „Biegen Sie links ab und gehen Sie 12 m.“, „Nehmen Sie den Aufzug „Aufzug 1“ in die Etage „2. OG“.“ und am Ende „Der Raum A.101 liegt rechts.“ (die Türseite erscheint nur, wenn die Raummarkierung deutlich links oder rechts der letzten Laufrichtung liegt).
- Gesamtstrecke und Gehzeit; sie stimmen mit der Routenberechnung des Türschilds und der Routen-Schnittstelle überein (Gehgeschwindigkeit 1,2 m/s, Treppe 15 s und Aufzug 30 s je Etagenwechsel).
- Zwei Schaltflächen rechts neben der Überschrift: **Barrierefrei** (nur Aufzüge) und **Kurzform** (Stichworte).

## Wenn keine Beschreibung erscheint

| Meldung | Ursache | Abhilfe |
|---|---|---|
| Kein Eingang festgelegt. | Das Gebäude hat keinen Eingang im Erdgeschoss. | Eingang setzen (siehe oben). |
| Der Eingang ist nicht an das Wegenetz angebunden. | Der Eingang hat keinen Wegpunkt. | Eingang anbinden. |
| Der Raum ist nicht an das Wegenetz angebunden. | Der Raum ist nicht platziert oder nicht angebunden. | Raum platzieren und anbinden. |
| Für die Karte fehlt der Maßstab. | Eine Karte auf dem Weg hat keine Referenzstrecke. | Referenzstrecke zeichnen. |
| Kein Weg gefunden … | Eingang und Raum liegen in getrennten Teilen des Wegenetzes. | Wege verbinden (Prüfliste der Karte). |
| Kein barrierefreier Weg gefunden. | Der Weg führt nur über Treppen. | Aufzug anbinden. |

## Rückbau

`V24` legt nur `building_entrance` an. Wird die Anwendung auf den Stand vor Feature 028 zurückgesetzt, bleibt die Tabelle ungenutzt; Karten und Wegenetz sind nicht betroffen.
