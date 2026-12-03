# Einrichtung des TRMNL-Türschilds für die Demo

Diese Anleitung zeigt, wie ein neues **TRMNL OG** (E-Ink, 800 × 480) das Türschild **eines Raums** aus Raumlotse anzeigt. Das Display holt sich seine Bilder von unserem eigenen Server (BYOS, „bring your own server“). Ein Konto bei TRMNL und deren Cloud sind dafür nicht nötig.

> **Stand der Überprüfung:** Die Server-Seite ist automatisiert getestet. Die Schritte am Gerät (Abschnitte 3 und 4) stammen aus der TRMNL-Dokumentation und wurden noch nicht mit dem echten Gerät durchgespielt; Bezeichnungen im Einrichtungsportal können abweichen. Abweichungen bitte hier nachtragen.

> Für einen normalen Bildschirm mit Übersicht über eine ganze Etage (inklusive Richtungen und Wegzeiten) siehe [`ETAGENDISPLAY-EINRICHTUNG.md`](ETAGENDISPLAY-EINRICHTUNG.md).

## 0. Voraussetzungen

- Raumlotse läuft im Internet unter einer **https-Adresse** (hier CloudFront; im Folgenden `https://raumlotse.example.org` als Platzhalter), und die Anpassungen aus [`UEBERGABE-COMPOSE-TRMNL.md`](UEBERGABE-COMPOSE-TRMNL.md) sind eingespielt (insbesondere `APP_PUBLIC_BASE_URL`).
- Ein Administratorkonto in Raumlotse.
- Das TRMNL OG mit Netzteil/USB-C-Kabel oder geladenem Akku und ein WLAN (2,4 GHz) mit Internetzugang, dessen Name und Passwort Sie kennen. Firmennetze mit Anmeldeseite (Captive Portal) funktionieren nicht.
- Ein Smartphone oder Laptop für das Einrichtungsportal des Displays.
- Ein **Beispielraum** mit mindestens einer Reservierung, die einen Veranstaltungstitel hat (Abschnitt 1).

## 1. Beispielraum vorbereiten

1. In Raumlotse als Administrator anmelden.
2. Einen Raum für die Demo wählen oder anlegen (zum Beispiel „Raum 2.14“ im „Haus A“, „2. OG“). Auf der Karte sollte er platziert sein, damit die Nachbarräume links und rechts auf dem Schild erscheinen (ohne Karte bleiben die Seitenstreifen leer, das Schild funktioniert trotzdem).
3. Eine Reservierung anlegen, die jetzt oder bald beginnt, mit dem Feld **Veranstaltung** (zum Beispiel „Statistik I, Übung“). Der Titel ist öffentlich: bitte keine Personennamen.
4. Optional: in den Nachbarräumen ebenfalls Reservierungen anlegen, dann zeigen die Seitenstreifen „Belegt“ und den Titel.

Die Vorschau am Bildschirm: `https://raumlotse.example.org/rooms/<Raum-ID>/display` (Anmeldung nötig). So soll das Display später aussehen.

## 2. Gerät auspacken und starten

1. TRMNL OG auspacken, Folie von der Anzeige ziehen, per USB-C laden oder anschließen.
2. Gerät einschalten. Beim ersten Start meldet es sich mit einem Hinweisbild und öffnet ein eigenes WLAN-Netz („TRMNL“).

Ein Gerät, das schon einmal eingerichtet war, muss zuerst zurückgesetzt werden (Abschnitt 6).

## 3. Einrichtungsmodus und WLAN-Portal

1. Mit dem Smartphone oder Laptop mit dem WLAN **TRMNL** des Displays verbinden. Das Einrichtungsportal öffnet sich automatisch; wenn nicht, im Browser `http://4.3.2.1` aufrufen.
2. Das **WLAN auswählen**, mit dem das Display ins Internet soll, und das Passwort eingeben.
3. Im Portal die Option für einen **eigenen Server** („Custom server“/„BYOS“) öffnen und dort eintragen:

   ```
   https://raumlotse.example.org
   ```

   Nur die Adresse, **ohne** `/api` und ohne Schrägstrich am Ende; das Gerät hängt `/api/setup` und `/api/display` selbst an.
4. Speichern. Das Display verbindet sich mit dem WLAN und ruft den Server auf.

Bei der Adresse ist die CloudFront-Adresse bzw. Ihre Domain gemeint. Ein Konto bei usetrmnl.com anzulegen oder das Gerät dort zu registrieren ist für diesen Weg nicht erforderlich (beim ersten Durchlauf bestätigen).

## 4. Zuordnen: Kennung eingeben, Raum wählen

1. Nach kurzer Zeit zeigt das Display den **Einrichtungsbildschirm**: „Dieses Display ist noch keinem Raum zugeordnet“ und eine **Kennung** aus 6 Zeichen (zum Beispiel `A1B2C3`).
2. In Raumlotse den **Administrationsmodus** einschalten und **Displays** öffnen.
3. Unter „Display einem Raum zuordnen“ die **Kennung** eingeben (oder in der Liste bei dem Gerät „Raum zuordnen“ wählen), den **Raum** wählen und **Zuordnen** klicken.
4. Der Zugang des Raums wird dabei automatisch angelegt; ein Token muss nicht kopiert werden.
5. Beim nächsten Abruf des Displays (spätestens nach 15 Minuten) erscheint das Türschild des Raums. Ein sofortiger Abruf geht durch einen kurzen Druck auf die Taste des Displays bzw. einen Neustart (laut TRMNL-Dokumentation, am Gerät prüfen).

## 5. Prüfen

**Am Display:** Haus und Stockwerk oben, der Raumname groß, rechts daneben der QR-Code, darunter „JETZT“ mit Titel und Zeit, „Danach“, der Tagesverlauf 08–20 Uhr (schraffiert = belegt) und links und rechts die Nachbarräume mit „Frei“, „Reserviert“ oder „Belegt“. Es gibt bewusst **keine Uhrzeit und kein Datum**: Das Bild ändert sich nur, wenn sich Inhalte ändern, das spart Strom.

**In Raumlotse:** Unter „Displays“ steht das Gerät mit Status „Zugeordnet“, „Zuletzt gesehen“ und der Batteriespannung.

**QR-Code:** Mit dem Smartphone scannen. Er führt über einen Kurzlink zur Check-in-Seite des Raums (Anmeldung nötig).

**Technisch (optional):**

```bash
curl -i https://raumlotse.example.org/api/c/AAAAAA     # 404 = Server erreichbar, Code unbekannt
```

Ein Test-Aufruf des Geräteprotokolls ohne das Gerät:

```bash
curl -s -H "ID: AA:BB:CC:00:00:99" https://raumlotse.example.org/api/setup
```

liefert JSON mit `api_key`, `friendly_id` und `image_url`. Der Aufruf legt ein Test-Display an, das in der Liste erscheint.

**Änderung testen:** Reservierung des Beispielraums ändern (zum Beispiel den Titel). Nach dem nächsten Abruf zeigt das Display den neuen Titel. Ein Ereignis, das gerade endet, verschwindet bis zu 15 Minuten später vom Display (feste Aktualisierung).

## 6. Fehlersuche

| Beobachtung | Mögliche Ursache und Abhilfe |
|---|---|
| Display zeigt keinen Einrichtungsbildschirm, nur eine Fehlermeldung zum Server | Adresse im Portal falsch oder Server nicht erreichbar. Adresse im Browser öffnen, `https://…/api/health` muss `ok` liefern. Portal erneut aufrufen (Gerät zurücksetzen). |
| Einrichtungsbildschirm bleibt, obwohl zugeordnet | Noch kein neuer Abruf: bis zu 15 Minuten warten oder Taste/Neustart. In „Displays“ prüfen, ob das Gerät „Zugeordnet“ ist und „Zuletzt gesehen“ aktuell ist. |
| „Nicht autorisiert“ auf dem Display | Der Zugang des Raums wurde widerrufen. Raum bearbeiten → „Display-Zugang“ → „Zugang erzeugen“, dann das Display unter „Displays“ erneut zuordnen. |
| Display zeigt ein altes Bild | CloudFront speichert `/api/*` zwischen (Cache-Policy „CachingDisabled“ nötig, siehe Übergabe-Dokument), oder die Aktualisierung steht noch aus. |
| Bild lädt nicht, Gerät meldet Fehler beim Bild | `APP_PUBLIC_BASE_URL` passt nicht zur erreichbaren Adresse (zum Beispiel `http` statt `https` oder `localhost`). |
| QR-Code führt auf eine Fehlerseite | `/api/**` erreicht das Backend nicht, oder `APP_PUBLIC_BASE_URL` ist falsch (siehe Übergabe-Dokument). |
| Seitenstreifen sind leer | Der Raum ist nicht auf einer Karte platziert, oder es gibt keinen Nachbarraum auf dieser Seite. |
| Zeitangaben stimmen nicht | Alle Zeiten folgen Europe/Berlin (Servereinstellung), nicht der Zeitzone des Geräts. |
| Batterie schnell leer | Aktualisierung seltener einstellen (`DISPLAY_REFRESH_SECONDS`, zum Beispiel 1800); das Gerät braucht gutes WLAN. |
| Zu viele Anfragen („429“) | Mehrere Geräte hinter einer Adresse oder Testschleife: `DISPLAY_RATE_LIMIT_PER_MINUTE` erhöhen. |

**Gerät zurücksetzen** (für eine neue Einrichtung): laut TRMNL-Dokumentation die Taste am Gerät mehrere Sekunden gedrückt halten, bis es neu startet und wieder das WLAN „TRMNL“ öffnet (am Gerät prüfen). Danach ab Abschnitt 3.

## 7. Display wechseln, entfernen, absichern

- **Anderer Raum:** unter „Displays“ „Zuordnung lösen“ und neu zuordnen.
- **Display außer Betrieb:** „Zuordnung lösen“. Das Gerät zeigt wieder den Einrichtungsbildschirm.
- **Zugang eines Raums sperren:** Raum bearbeiten → „Display-Zugang“ → „Zugang widerrufen“. Alle zugeordneten Displays zeigen „Nicht autorisiert“.
- **Token erneuern:** ändert nur den Zugang für Browser-Displays; zugeordnete TRMNL-Geräte laufen weiter.
- Die Titel auf dem Schild sind öffentlich. Bitte keine Personennamen in Veranstaltungstiteln verwenden.

## 8. Optional: Türschild im Browser (ohne TRMNL)

Raum bearbeiten → „Display-Zugang“ → „Zugang erzeugen“ zeigt **einmalig** einen Token und eine Adresse der Form `https://raumlotse.example.org/display/sign#token=…`. Diese Adresse in einem Kiosk-Browser öffnen. Der Token steht hinter dem `#` und wird nie an den Server oder in Logs übertragen. Das Schild aktualisiert sich jede Minute.
