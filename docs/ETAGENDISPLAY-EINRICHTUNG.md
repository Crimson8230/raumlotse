# Einrichtung des Etagen-Displays

Das Etagen-Display zeigt auf einem normalen Bildschirm (Monitor oder Tablet, Kiosk-Browser, dauerhaft an) **alle Räume einer Etage**: Status, Veranstaltungstitel und, wenn das Display auf der Karte platziert ist, **Richtungspfeil und Wegzeit** zu jedem Raum. Passen nicht alle Räume auf eine Seite, wechselt die Anzeige automatisch durch die Seiten („Seite 2 von 3“).

Es ist **kein E-Paper-Display**: Es nutzt Farbe (aus den Design-Tokens), Uhrzeit, Datum und „Stand“. Für das E-Ink-Türschild gilt weiter [`TRMNL-EINRICHTUNG.md`](TRMNL-EINRICHTUNG.md).

## 0. Voraussetzungen

- Raumlotse läuft unter einer https-Adresse (im Folgenden `https://raumlotse.example.org`), die Anpassungen aus [`UEBERGABE-COMPOSE-TRMNL.md`](UEBERGABE-COMPOSE-TRMNL.md) sind eingespielt (Migration V23, Regel für `/display/floor`).
- Ein Administratorkonto.
- Für Richtungen und Wegzeiten: Die Karte der Etage hat ein Wegenetz mit **Referenzstrecke** (Maßstab), und die Räume sind am Wegenetz angebunden (Feature 023/024). Ohne das zeigt das Display Status und Titel, aber keine Wege.

## 1. Display anlegen und Zugang erzeugen

1. Als Administrator anmelden, **Administration → Etagen-Displays**.
2. Haus und Etage wählen, Namen des Displays eingeben (zum Beispiel „Aufzugsflur“) und **Display anlegen**. Pro Etage sind mehrere Displays möglich (verschiedene Standorte, verschiedene Richtungen); der Name ist je Etage eindeutig.
3. Beim Display **Zugang erzeugen**. Das Token und die **Adresse für den Kiosk-Browser** werden **nur einmal** angezeigt: Adresse kopieren und sicher ablegen. Raumlotse speichert nur einen Hash; ein verlorenes Token kann nicht erneut angezeigt, nur ersetzt werden.
4. **Zugang erneuern** macht das alte Token sofort ungültig, **Zugang widerrufen** sperrt das Display (es zeigt danach „Nicht autorisiert“). Beides fragt vorher nach.

Die Adresse hat die Form `https://raumlotse.example.org/display/floor#token=…`. Das Token steht hinter dem `#` (Fragment) und wird deshalb nie an einen Server geschickt und steht in keinem Log. Optional lässt sich die Zeit pro Seite einstellen: `…#token=…&interval=15` (Sekunden, 5 bis 60, Standard 12).

Ein Token gibt **nur die Daten der Etage seines Displays** frei, nichts anderes (keine Personennamen, keine Notizen, keine anderen Etagen).

## 2. Display auf der Karte platzieren (für Richtungen und Wegzeiten)

1. **Administration → Karten bearbeiten**, Karte der Etage öffnen.
2. Bei **Etagen-Displays** „Displays anzeigen“ einschalten, beim Display **Platzieren** wählen und auf die Karte klicken, **wo der Bildschirm hängt**. Mit **Verschieben** lässt sich die Stelle ändern.
3. **Wegenetz anzeigen** einschalten, beim Display **Anbinden** wählen und auf den **Wegpunkt** klicken, an dem man **vor dem Bildschirm steht** (Flurpunkt vor dem Display).
4. Die Blickrichtung ergibt sich aus der Lage: Wer am Wegpunkt steht, schaut zum Display-Marker. „Geradeaus“ ist also die Richtung zum Bildschirm, links und rechts folgen daraus. Der Marker darf deshalb nicht genau auf dem Wegpunkt liegen.

In der Liste steht pro Display, ob alles vollständig ist („angebunden“) oder was fehlt. Bestehende Karten, Raummarker und gezeichnete Wege bleiben unverändert; Displays sind eine eigene, zusätzliche Ebene.

## 3. Im Kiosk-Browser öffnen

1. Auf dem Bildschirm einen Browser im Vollbild/Kiosk-Modus starten und die Adresse aus Schritt 1 öffnen (zum Beispiel Chromium: `chromium --kiosk "https://raumlotse.example.org/display/floor#token=…"`).
2. Bildschirm-Energiesparen und automatische Sperre des Geräts ausschalten.
3. Die Seite lädt die Daten jede Minute neu und bleibt dabei auf der gerade gezeigten Seite. Die Uhrzeit läuft lokal im Browser.

## 4. Fehlersuche

| Beobachtung | Ursache und Abhilfe |
|---|---|
| „Kein Zugangstoken in der Adresse“ | Die Adresse wurde ohne `#token=…` geöffnet oder beim Kopieren gekürzt. Vollständige Adresse verwenden. |
| „Nicht autorisiert: …“ | Token ungültig, erneuert oder widerrufen. Unter Etagen-Displays neuen Zugang erzeugen und die neue Adresse öffnen. Ohne Eingriff probiert die Seite es weiter, sieht aber erst nach dem Neuladen mit der neuen Adresse wieder Daten. |
| Immer „Nicht autorisiert“, obwohl das Token stimmt | CloudFront gibt den Header `Authorization` nicht weiter (Origin-Request-Policy `AllViewer` bzw. Header freigeben, siehe Übergabe-Dokument, Schritt 4). |
| Beim Aufruf von `/display/floor` erscheint eine Fehlerseite | Die Regel „Fehlerseite → `index.html`“ in CloudFront/S3 fehlt (wie bei `/display/sign`). |
| „Verbindung unterbrochen“ unten | Netz oder Server kurz nicht erreichbar. Die letzten Daten bleiben stehen, die Seite erholt sich von selbst. |
| HTTP 429 in der Browser-Konsole | Zu viele fehlerhafte Anfragen von dieser Adresse (Rate-Limit). Einige Minuten warten, Token prüfen. |
| Keine Pfeile und Wegzeiten, Spalte fehlt | Display nicht platziert oder nicht angebunden, siehe Liste unter Etagen-Displays und Abschnitt 2. |
| Pfeil „–“ bei einzelnen Räumen | Der Raum ist nicht am Wegenetz angebunden oder vom Display aus nicht erreichbar. |
| Falsche Richtung | Marker oder Wegpunkt des Displays verschieben (Abschnitt 2, Punkt 4). |
| Raum fehlt in der Liste | Nur aktive Räume der Etage werden gezeigt. |
