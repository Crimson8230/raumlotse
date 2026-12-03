# Übergabe: Anpassungen für das TRMNL-Türschild (Feature 026) im AWS-Setup

Für die Person, die das AWS-Setup betreibt. Grundlage ist das zugesandte `docker-compose.yml` und die Beschreibung des Aufbaus:

- **EC2:** `docker compose` mit `db` (Postgres) und `backend` (Image aus ECR, `…/raumlotse-backend:latest`)
- **S3:** das Frontend als statische Dateien
- **CloudFront:** liefert S3 (Frontend) und den EC2-Port 8080 (Pfad `/api/*`) unter einer https-Adresse aus

Es braucht **keinen neuen Container, keinen neuen Port und kein neues CloudFront-Verhalten („Behavior“)**. Der QR-Kurzlink liegt bewusst unter `/api/c/…`, damit die vorhandene Weiterleitung von `/api/*` genügt. Es sind fünf Schritte.

## 1. Neues Backend-Image bauen und nach ECR schieben

Das Compose-File baut nicht selbst, es zieht `:latest` aus ECR. Also aus dem Stand der Branch `026-trmnl-display-token` (bzw. nach dem Merge) bauen und pushen (Befehle als Beispiel, Konto/Region wie im Compose-File):

```bash
cd backend
docker build -t 566255311557.dkr.ecr.eu-north-1.amazonaws.com/raumlotse-backend:latest .
aws ecr get-login-password --region eu-north-1 | docker login --username AWS --password-stdin 566255311557.dkr.ecr.eu-north-1.amazonaws.com
docker push 566255311557.dkr.ecr.eu-north-1.amazonaws.com/raumlotse-backend:latest
```

Falls das Image bisher über eine Pipeline gebaut wird, diese verwenden. Das Backend enthält neu: Datenbank-Migration `V22` (legt Tabellen und eine Spalte an, löscht nichts), Schriften und eine QR-Bibliothek.

## 2. Compose-File und `.env` auf dem EC2

Im Compose-File beim Service `backend` unter `environment:` **eine Zeile ergänzen** (die anderen beiden sind optional):

```yaml
      APP_PUBLIC_BASE_URL: ${APP_PUBLIC_BASE_URL:?Set APP_PUBLIC_BASE_URL in .env}
      # optional (Standardwerte im Backend): Aktualisierung in Sekunden und Limit pro Minute und Client
      # DISPLAY_REFRESH_SECONDS: ${DISPLAY_REFRESH_SECONDS:-900}
      # DISPLAY_RATE_LIMIT_PER_MINUTE: ${DISPLAY_RATE_LIMIT_PER_MINUTE:-30}
```

In der `.env` neben dem Compose-File:

```
APP_PUBLIC_BASE_URL=https://dxxxxxxxxxxxx.cloudfront.net
```

Das ist die https-Adresse von CloudFront (oder die eigene Domain), **ohne** Schrägstrich am Ende und ohne Pfad. Daraus bildet das Backend die Bild-Adresse für das Display und den QR-Link. Ist der Wert falsch (zum Beispiel `http://localhost:8080`), lädt das Display kein Bild und der QR-Code führt ins Leere.

Dann auf dem EC2:

```bash
docker compose pull backend
docker compose up -d backend
docker compose logs backend | grep -i "version \"22\""     # Migration V22 wurde ausgeführt
```

## 3. Frontend neu bauen und nach S3 hochladen

Die Oberfläche hat neue Seiten (Administration → „Displays“, Display-Zugang am Raum, neues Türschild, `/display/sign`). Also das Frontend neu bauen (`cd frontend && npm ci && npm run build`), den Inhalt von `frontend/dist` nach S3 hochladen und CloudFront invalidieren (`/*`).

## 4. CloudFront: nur prüfen, nichts Neues anlegen

Beim bestehenden Behavior für `/api/*`:

| Einstellung | Soll | Warum |
|---|---|---|
| Erlaubte Methoden | alle (GET, HEAD, OPTIONS, PUT, POST, PATCH, DELETE) | Die Anwendung nutzt sie schon; `POST /api/log` des Displays braucht POST |
| Cache-Policy | **CachingDisabled** | Display-Antworten und Bilder dürfen nicht zwischengespeichert werden |
| Origin-Request-Policy | **AllViewer** (oder AllViewerExceptHostHeader) | **Wichtig:** Das Display authentifiziert sich über die Header `ID` und `Access-Token`; ein Browser-Display über `Authorization`. Werden diese Header nicht an das Backend weitergereicht, bekommt das Display immer „nicht autorisiert“ bzw. 400. Alternativ diese Header einzeln weiterleiten (`ID`, `Access-Token`, `Authorization`, `Battery-Voltage`, `RSSI`, `FW-Version`). |
| Ursprungsprotokoll | HTTP auf Port 8080 ist in Ordnung | TLS endet bei CloudFront |

Das Frontend-Verhalten (S3) bleibt unverändert; `/display/sign` ist eine normale Seite der App und braucht dieselbe „Fehlerseite → index.html“-Regel wie `/rooms/…`.

## 5. Sicherheit (bitte beachten)

- **Port 8080 nur für CloudFront öffnen:** In der Security Group des EC2 den Zugriff auf 8080 auf die verwaltete Präfixliste `com.amazonaws.global.cloudfront.origin-facing` beschränken. Sonst kann jemand das Backend direkt ansprechen und das Rate-Limiting mit selbst gesetzten `X-Forwarded-For`-Headern umgehen. (Das Backend nimmt als Client-Adresse den **letzten** Eintrag von `X-Forwarded-For`, den CloudFront anhängt; die Anzahl der vertrauten Proxys ist `DISPLAY_TRUST_PROXY_HOPS`, Standard 1.)
- **Port 5432 (Postgres) nicht ins Internet:** Im Compose-File ist `5432:5432` veröffentlicht. Bitte in der Security Group sicherstellen, dass der Port von außen nicht erreichbar ist (oder die Zeile `ports:` beim Service `db` entfernen).
- Geheimnisse (Token, Geräte-Zugang) liegen nur als SHA-256-Hash in der Datenbank und stehen in keinem Log.

## Prüfen (von außerhalb des Servers)

```bash
# 1. Gerätepfad kommt an, Header werden durchgereicht: erwartet 200 mit JSON (api_key, friendly_id, image_url)
curl -s -H "ID: AA:BB:CC:00:00:99" https://dxxxxxxxxxxxx.cloudfront.net/api/setup

# 2. Kurzlink: erwartet 404 vom Backend (Code unbekannt), keine HTML-Seite
curl -i https://dxxxxxxxxxxxx.cloudfront.net/api/c/AAAAAA
```

Zu 1: Kommt „400 Geräte-ID fehlt“, werden die Header in CloudFront nicht weitergegeben (Schritt 4). Der Aufruf legt ein Test-Display an, das später unter „Displays“ erscheint; es kann ignoriert werden.

## Zum Abhaken

- [ ] Neues Backend-Image in ECR, `docker compose pull backend && up -d backend`, Migration V22 im Log
- [ ] `APP_PUBLIC_BASE_URL` in `.env` und im Compose-File
- [ ] Frontend neu gebaut, nach S3 hochgeladen, CloudFront invalidiert
- [ ] CloudFront `/api/*`: alle Methoden, CachingDisabled, Header `ID` und `Access-Token` werden weitergereicht
- [ ] Security Group: 8080 nur von CloudFront, 5432 nicht öffentlich
- [ ] Beide `curl`-Prüfungen liefern die erwarteten Antworten

---

# Nachtrag: Etagen-Display (Feature 027)

**Für Compose und AWS ändert sich nichts Neues:** kein neuer Container, kein neuer Port, keine neue Umgebungsvariable, kein neues CloudFront-Behavior. Der Aufruf der Etagen-Anzeige läuft über `/api/floor-display` und damit über das vorhandene Behavior für `/api/*`. Zu tun ist nur:

1. **Neues Backend-Image** wie in Schritt 1 (enthält die Migration **V23**; sie legt nur neue Tabellen an und ändert keine bestehende, Karten, Marker und Wege bleiben unberührt). **Vorher ein Backup der Datenbank ziehen**, zum Beispiel `docker compose exec db pg_dump -U <Benutzer> <Datenbank> > raumlotse-vor-v23.sql`. Im Log erscheint „Migrating schema … to version 23“.
2. **Frontend neu bauen und nach S3 hochladen, CloudFront invalidieren** wie in Schritt 3.
3. **CloudFront/S3: die Seite `/display/floor`** ist wie `/display/sign` eine normale Seite der App und braucht dieselbe Regel „Fehlerseite → `/index.html`“. Ist sie für `/display/sign` eingerichtet (die allgemeine 403/404-Regel), gilt sie auch hier. Der Header `Authorization` muss weitergereicht werden (siehe Schritt 4, steht dort schon).

Prüfen: `curl -i https://dxxxxxxxxxxxx.cloudfront.net/api/floor-display` liefert **401** (JSON mit `DISPLAY_UNAUTHORIZED`), und `https://dxxxxxxxxxxxx.cloudfront.net/display/floor` zeigt die App-Seite („Kein Zugangstoken in der Adresse“), keine Fehlerseite von CloudFront.

Zum Abhaken: [ ] Backup, [ ] Image mit V23 im Log, [ ] Frontend hochgeladen und invalidiert, [ ] beide Prüfungen oben. Einrichtung des Displays selbst: [`ETAGENDISPLAY-EINRICHTUNG.md`](ETAGENDISPLAY-EINRICHTUNG.md).
