# Übergabe: Anpassungen am Compose-Setup für das TRMNL-Türschild (Feature 026)

Für die Person, die das AWS-Setup mit dem eigenen docker-compose betreibt. Es braucht **keinen neuen Container, kein neues Image und keine neue Abhängigkeit im Compose-File**. Es sind vier kleine Punkte.

## 1. Backend-Image neu bauen und starten (Pflicht)

Das Backend enthält neu: Flyway-Migration `V22__display_tokens_and_devices.sql` (legt drei Tabellen/Spalten an, löscht nichts), Schriften und die QR-Bibliothek. Also das Image aus dem Stand dieser Branch bauen und das Backend neu starten; die Migration läuft beim Start automatisch.

```bash
docker compose build backend && docker compose up -d backend
```

Hinweis: Die gestashte Arbeit an Feature 025 hat ebenfalls eine Migration `V21`. Wer zuletzt merged, nummeriert seine Migration um (V22 ist hier vergeben).

## 2. Umgebungsvariablen am Backend (eine Pflicht, zwei optional)

Im Compose-File beim Service `backend` unter `environment:` ergänzen:

```yaml
      # Pflicht: öffentliche https-Adresse der Anwendung, OHNE Schrägstrich am Ende.
      # Daraus entstehen die Bild-Adresse für das Display und der QR-Link (…/c/XXXXXXXX).
      APP_PUBLIC_BASE_URL: ${APP_PUBLIC_BASE_URL:?Set APP_PUBLIC_BASE_URL in .env}
      # Optional: Aktualisierungsintervall des Displays in Sekunden (Standard 900 = 15 Minuten)
      DISPLAY_REFRESH_SECONDS: ${DISPLAY_REFRESH_SECONDS:-900}
      # Optional: Anfragen pro Minute und Client für die öffentlichen Display-Pfade (Standard 30)
      DISPLAY_RATE_LIMIT_PER_MINUTE: ${DISPLAY_RATE_LIMIT_PER_MINUTE:-30}
```

und in der `.env` auf dem Server zum Beispiel:

```
APP_PUBLIC_BASE_URL=https://raumlotse.example.org
```

Der Wert muss genau die Adresse sein, unter der das Display den Server erreicht. Ist er falsch (zum Beispiel `http://localhost:8080`), lädt das Display kein Bild und der QR-Code führt ins Leere.

`SERVER_FORWARD_HEADERS_STRATEGY` ist im Backend bereits auf `framework` voreingestellt; dafür ist nichts zu tun, solange der Proxy die Header aus Punkt 3 setzt.

## 3. Was die bestehende HTTPS-Auslieferung (Proxy / Load Balancer / CDN) leisten muss

Wie die Auslieferung heute aufgebaut ist, ist nicht bekannt. Diese Punkte bitte gegenprüfen:

| Anforderung | Warum |
|---|---|
| `/api/**` wird an das Backend (Port 8080) weitergeleitet | Das Display ruft `/api/setup`, `/api/display`, `/api/display/image/…`, `/api/log` auf (die ersten beiden ohne Anmeldung) |
| **`/c/**` wird an das Backend weitergeleitet** (neu) | Kurzlink des QR-Codes (`/c/<8 Zeichen>`), leitet auf die Check-in-Seite weiter |
| `/display/sign` liefert die Frontend-App (index.html, wie jede andere Seite) | Nur für einen Browser als Display; für das TRMNL nicht nötig |
| Header `X-Forwarded-For` und `X-Forwarded-Proto` werden gesetzt | Rate-Limiting pro Client und korrekte Adressen |
| Vor den Pfaden `/api/setup`, `/api/display`, `/api/display/image/*`, `/api/log`, `/api/door-sign`, `/c/*` liegt **keine** Anmeldung (kein Basic-Auth, keine WAF-Regel „nur mit Cookie“) | Das Display hat keine Sitzung |
| Antworten unter `/api/display*` werden **nicht** zwischengespeichert (CDN: Cache aus bzw. „CachingDisabled“) | Sonst sieht das Display veraltete Bilder |
| Das TLS-Zertifikat ist öffentlich vertrauenswürdig (z. B. Let’s Encrypt oder AWS-Zertifikat) und die Kette vollständig | Die Firmware prüft Zertifikate; selbstsignierte Zertifikate funktionieren in der Regel nicht |
| Anfragen dürfen mindestens 8 KB Body haben (`POST /api/log`) | Das Display schickt kleine Log-Meldungen |

Prüfen mit zwei Befehlen von außerhalb des Servers (Adresse anpassen):

```bash
curl -i https://raumlotse.example.org/c/AAAAAAAA          # erwartet: 404 vom Backend (nicht 403/502, keine HTML-Startseite)
curl -i -H "ID: AA:BB:CC:00:00:99" https://raumlotse.example.org/api/setup   # erwartet: 200 mit JSON (api_key, friendly_id, image_url)
```

Der zweite Aufruf legt ein Test-Display an; es erscheint später in der Liste unter „Displays“ und kann ignoriert werden.

## 4. Sicherheit und Betrieb

- Ohne HTTPS funktioniert das Display auch, aber das Gerätegeheimnis und der Zugangstoken laufen unverschlüsselt. Für die Demo im Internet bitte HTTPS verwenden (hier ohnehin vorhanden).
- Es werden keine Geheimnisse im Klartext gespeichert (nur SHA-256-Hashes) und keine in Logs geschrieben.
- Speicher: Der Bild-Cache liegt im Arbeitsspeicher des Backends (ein kleines PNG, unter 15 KB, pro Raum). Kein zusätzlicher RAM-Bedarf nennenswert.
- Zurücksetzen/Entfernen: Zugänge können in der Anwendung widerrufen werden (Raum bearbeiten → Display-Zugang). Datenbank-Rollback der Migration ist nicht vorgesehen.

## Zusammenfassung zum Abhaken

- [ ] Backend-Image neu gebaut, Backend neu gestartet (V22 in den Logs: „Migrating schema … to version „22““)
- [ ] `APP_PUBLIC_BASE_URL` in `.env` und im Compose-File gesetzt
- [ ] Proxy leitet `/api/**` **und `/c/**`** an das Backend, setzt `X-Forwarded-*`, cached `/api/display*` nicht
- [ ] Beide `curl`-Prüfungen oben liefern die erwarteten Antworten
