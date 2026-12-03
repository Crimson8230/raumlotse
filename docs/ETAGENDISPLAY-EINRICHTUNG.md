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

### Aktualisierung der Daten (`refresh`)

Mit `refresh` legen Sie fest, wie oft das Display die Daten vom Server neu lädt. Der Parameter steht wie `token` und `interval` hinter dem `#` und wird nie an einen Server geschickt.

- **Standard:** 60 Sekunden, wenn `refresh` fehlt. Bestehende Displays ändern sich nicht.
- **Bereich:** 5 bis 300 Sekunden, nur ganze Zahlen. Kleinere oder größere Werte werden auf 5 bzw. 300 gesetzt. Ungültige Angaben (zum Beispiel `refresh=abc` oder `refresh=7.5`) werden ignoriert, dann gilt der Standard.
- **Beispiel, alle 15 Sekunden:** `https://raumlotse.example.org/display/floor#token=…&refresh=15`
- **Zusammen mit `interval`:** `…#token=…&interval=12&refresh=15`. `interval` bestimmt nur den Seitenwechsel bei vielen Räumen, `refresh` nur das Nachladen; beide sind unabhängig voneinander.
- **Empfehlung:** Monitore 10 bis 30 Sekunden, E-Paper-Displays 120 bis 300 Sekunden.

**Rate-Limit.** Der Server begrenzt Display-Abrufe je Adresse auf `DISPLAY_RATE_LIMIT_PER_MINUTE` (Standard 30 pro Minute). Ein einzelnes Display kommt auch bei `refresh=5` nur auf 12 Abrufe pro Minute. Stehen mehrere Displays hinter derselben Adresse (NAT, gemeinsamer Proxy), teilen sie sich das Limit:

| `refresh` | Abrufe pro Minute und Display | Displays hinter einer Adresse (Limit 30) |
|---|---|---|
| 5 s | 12 | 2 |
| 10 s | 6 | 5 |
| 15 s | 4 | 7 |
| 30 s | 2 | 15 |
| 60 s | 1 | 30 |

Andere Abrufe von derselben Adresse (zum Beispiel Türschilder oder fehlgeschlagene Zugriffe) zählen mit; lassen Sie etwas Reserve oder erhöhen Sie `DISPLAY_RATE_LIMIT_PER_MINUTE`. Antwortet der Server trotzdem mit „429“, wartet das Display mindestens die vom Server genannte Zeit (`Retry-After`, höchstens 300 Sekunden), sonst bis zum nächsten regulären Abruf, und zeigt bis dahin die letzten Daten.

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
3. Die Seite lädt die Daten standardmäßig jede Minute neu (einstellbar mit `refresh`, siehe Schritt 1) und bleibt dabei auf der gerade gezeigten Seite. Die Uhrzeit läuft lokal im Browser.

## 4. Fehlersuche

| Beobachtung | Ursache und Abhilfe |
|---|---|
| „Kein Zugangstoken in der Adresse“ | Die Adresse wurde ohne `#token=…` geöffnet oder beim Kopieren gekürzt. Vollständige Adresse verwenden. |
| „Nicht autorisiert: …“ | Token ungültig, erneuert oder widerrufen. Unter Etagen-Displays neuen Zugang erzeugen und die neue Adresse öffnen. Ohne Eingriff probiert die Seite es weiter, sieht aber erst nach dem Neuladen mit der neuen Adresse wieder Daten. |
| Immer „Nicht autorisiert“, obwohl das Token stimmt | CloudFront gibt den Header `Authorization` nicht weiter (Origin-Request-Policy `AllViewer` bzw. Header freigeben, siehe Übergabe-Dokument, Schritt 4). |
| Beim Aufruf von `/display/floor` erscheint eine Fehlerseite | Die Regel „Fehlerseite → `index.html`“ in CloudFront/S3 fehlt (wie bei `/display/sign`). |
| „Verbindung unterbrochen“ unten | Netz oder Server kurz nicht erreichbar. Die letzten Daten bleiben stehen, die Seite erholt sich von selbst. |
| HTTP 429 in der Browser-Konsole | Zu viele Anfragen von dieser Adresse (Rate-Limit), etwa durch fehlerhafte Zugriffe oder viele Displays mit kurzem `refresh`. Das Display wartet automatisch; dauerhaft: `refresh` erhöhen oder `DISPLAY_RATE_LIMIT_PER_MINUTE` anheben (siehe Schritt 1). Token prüfen. |
| Keine Pfeile und Wegzeiten, Spalte fehlt | Display nicht platziert oder nicht angebunden, siehe Liste unter Etagen-Displays und Abschnitt 2. |
| Pfeil „–“ bei einzelnen Räumen | Der Raum ist nicht am Wegenetz angebunden oder vom Display aus nicht erreichbar. |
| Falsche Richtung | Marker oder Wegpunkt des Displays verschieben (Abschnitt 2, Punkt 4). |
| Raum fehlt in der Liste | Nur aktive Räume der Etage werden gezeigt. |
