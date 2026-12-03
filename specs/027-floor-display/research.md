# Research: Etagen-Display

## D1 – Token pro Display, nicht pro Etage
- **Decision**: `floor_display_token` gehört zu einem `floor_display`; ein aktiver Token je Display (partieller Unique-Index wie bei `display_token`).
- **Rationale**: Wegangaben hängen am Standort; zwei Displays einer Etage brauchen verschiedene Daten. Der Token gibt trotzdem nur die Daten der Etage seines Displays frei. Getrennte Tabelle/Endpunkt ⇒ Raum-Token ≠ Etagen-Token ohne Sonderlogik (FR-005).
- **Alternatives**: Token pro Etage (verworfen: kein Standort); `display_token` um `floor_display_id` erweitern (verworfen: ALTER, Bestandsschutz).

## D2 – Datenmodell additiv, keine Änderung bestehender DTOs
- **Decision**: Vier neue Tabellen; Platzierung/Anbindung sind Spiegel von `room_placement`/`room_path_attachment` mit Display als Schlüssel. Bestehende `network()`-Antworten bleiben unverändert; der Display-Teil kommt über `GET /api/maps/{mapId}/floor-displays`.
- **Rationale**: Die Karten- und Wegedaten sind produktiv angelegt; die einfachste sichere Lösung ist, sie nicht anzufassen. Konsequenz: die Prüfliste („nicht angebundene …“) wird im Frontend aus beiden Quellen zusammengeführt, `PathIssuesResponse` bleibt unverändert.
- **Alternatives**: `MapNetworkResponse` um Displays erweitern (verworfen: Vertragsänderung, Risiko für 023/024-Tests und Frontend).

## D3 – Wegangabe aus vorhandenen Routing-Bausteinen
- **Decision**: `FloorDisplayFeedService` baut den `RoutingGraph` einmal (`RoutingGraph.build(network.network(), mapInfos, false)` wie `RoutingService`), berechnet **einen** Dijkstra-Baum ab dem Anbindungs-Wegpunkt des Displays (`RouteCalculator.tree(graph, waypoint, mapId)`) und liest je Raum `meters`, `firstHop`. Sekunden = `round(meters / RoutingDefaults.WALKING_SPEED_MPS)`, Meter auf 0,1 gerundet (identisch zu `NeighborCalculator`).
- **Rationale**: SC-010 verlangt Parität zu 024; Wiederverwendung statt Neuberechnung. Ein Baum je Display statt je Raum ⇒ schnell.
- **Alternatives**: `RoutingService.route` je Raum (verworfen: N Graph-Aufbauten); `neighborsForFloor` (verworfen: max. 3 je Seite, 3 Richtungen, Treppen/Aufzüge, Quelle ist ein Raum).
- **Offen/bewusst**: `RoutingService.mapInfos()` ist paketprivat; `FloorDisplayFeedService` liegt im gleichen Paket `service` und nutzt es (keine Änderung).

## D4 – Richtung: acht Sektoren
- **Decision**: Blickvektor `f` = Display-Markierung − Anbindungspunkt (in Pixeln, mit Kartenbreite/-höhe skaliert, wie in `NeighborCalculator`); Schrittvektor `s` = Vektor zum `firstHop` (liegt der Raum am selben Wegpunkt, Vektor zur Raummarkierung wie in 024). Winkel vorzeichenbehaftet (links positiv, y-Achse nach unten beachtet) → `sector = round(angle / 45°)` mod 8: 0 geradeaus (↑), ±1 vorne links/rechts (↖/↗), ±2 links/rechts (←/→), ±3 hinten links/rechts (↙/↘), 4 hinter Ihnen (↓). Sektorgrenzen bei ±22,5°, ±67,5°, ±112,5°, ±157,5°.
- **Rationale**: Board kennt sechs Wörter; acht deckt Diagonalen hinten ab. Die Straight-Toleranz von 024 (`STRAIGHT_TOLERANCE_DEGREES`) gilt für das Türschild und bleibt unberührt.
- **Randfälle**: Display liegt auf dem Anbindungspunkt (|f| unter Epsilon) ⇒ Grund `NO_ORIENTATION`; Raum am selben Wegpunkt (0 m) ⇒ Meter 0, Richtung aus Raummarkierung, Anzeige „direkt hier“ wenn < 1 m.
- **Alternatives**: Himmelsrichtungen (verworfen: Karte hat keine Nordung).

## D5 – Seitenaufteilung im Browser
- **Decision**: Der Feed enthält alle aktiven Räume der Etage natürlich nach Name sortiert (`Intl.Collator('de', {numeric:true})` auch serverseitig stabil per gleicher Regel); die Seite misst die Höhe des Listenbereichs (`ResizeObserver`) und teilt durch eine feste Mindest-Zeilenhöhe (Token-basiert, rem). Seiten gleichmäßig befüllt (`ceil(n / pages)` je Seite). Wechsel per `setInterval` (Standard 12 s, `?interval=5..60` im Fragment neben `token`).
- **Rationale**: Bildschirmgröße ist nur im Browser bekannt; Server bleibt zustandslos.
- **Alternatives**: Paging am Server (verworfen: braucht Bildschirmgröße und Zustand je Display).
- **Einstellung**: `#token=…&interval=15` (Fragment, nie am Server); ungültige Werte ⇒ Standard bzw. Grenzwert.

## D6 – Aktualisierung und Fehlerzustände
- **Decision**: Eigener Hook `useFloorDisplayFeed`: Abruf alle 60 s; Zustand `{data, lastOk, offline, denied}`; Fehler ⇒ `offline = true`, Daten bleiben; 401 ⇒ `denied = true`, Daten werden verworfen, Abruf geht weiter (FR-026). Seitenindex liegt in der Komponente und wird bei neuem Feed nur geklemmt (`min(index, pages-1)`), nie auf 0 gesetzt. Uhr lokal (`setInterval` 1 s auf Minutengrenze genügt; Anzeige HH:MM).
- **Rationale**: Anders als beim Türschild muss ein widerrufener Token Daten sofort entfernen; deshalb eigener Hook, keine Änderung an `useDoorSignFeed`.
- **Bewegung**: `window.matchMedia('(prefers-reduced-motion: reduce)')` ⇒ kein Überblenden (CSS-Klasse nur ohne Reduktion).

## D7 – Zustand und Titel (022)
- **Decision**: Zustand `OCCUPIED/RESERVED/AVAILABLE` und Titel wie `DoorSignService.neighbor` (Reservation-Repository `findCovering`, `getEventTitle`); nächster Eintrag = nächste Reservierung mit Start nach `now` innerhalb von 24 h (RESERVED/ACTIVE). Fehlender Titel ⇒ Feld `title: null`, die Seite zeigt „belegt“.
- **Rationale**: Gleiches Verhalten wie beim Türschild. Einzelabfragen je Raum sind bei ≤ 40 Räumen akzeptabel (Perf-Test); ein Batch-Query ist nur bei Messung nötig (YAGNI).
- **Datenschutz**: Das DTO hat keine Felder für Personen/Notizen (Typebene, kein Filtern).

## D8 – Autorisierung
- **Decision**: `GET /api/floor-display` öffentlich (Bearer-Token, wie `/api/door-sign`) mit `DisplayRequestGuard.limit/unauthorized`; Verwaltung `/api/admin/floors/{id}/displays`, `/api/admin/floor-displays/{id}…` = ADMIN; Karten-Display-Schreibzugriffe = `MAP_MANAGE`; Lesen `/api/maps/{id}/floor-displays` = `READ`. `AuthorizationMatrixTest.PUBLIC_DISPLAY_ENDPOINTS` + `GET /api/floor-display`; Regeln im `RoleAccessFilter`.
- **Rationale**: Gleiches Muster wie 026; Platzieren ist Kartenpflege (`MAP_MANAGE`, wie Anbindungen).

## D9 – Frontend-Wiederverwendung
- **Decision**: `RoomDisplayTokenPanel` als Vorbild (kopieren und auf Display-IDs anpassen, nicht verallgemeinern – Bestandsschutz der 026-Tests); Zeit-/Titel-Helfer aus `doorSignLogic.ts` (`time`, `timeRange`, Titelkürzung) importieren, wo passend; `ConnectionLayer` als Vorbild für `FloorDisplayLayer`; `AttachmentPanel` unverändert, daneben `DisplayAttachmentPanel`. Karteneditor-Ebene wird hinter der bestehenden Umschaltung „Wegenetz“ als zusätzliche Checkbox „Displays“ angeboten.
- **Design-Tokens**: Farben nur über Tokens wie in `DoorSign.css`; Muster für „belegt“ per CSS-Gradient aus Token-Farben; `pages.rules.test.ts` prüft rohe Farbwerte.

## D10 – Betrieb hinter CloudFront
- **Decision**: Keine Änderung der Distribution: `/display/floor` ist eine App-Route (bestehende Fehlerseite→`index.html`-Regel deckt alle Pfade ab; Doku nennt die Route ausdrücklich), `/api/floor-display` liegt unter `/api/*`, `Authorization` wird laut Übergabe-Doku bereits weitergereicht. Compose unverändert. `docs/UEBERGABE-COMPOSE-TRMNL.md` erhält nur einen Hinweis (Route + Datenbanksicherung), Compose/AWS: „keine Änderung“.

## D11 – QR-Code
- **Decision**: Keiner. Board „Etagenanzeige“ enthält keinen; der Kurzlink `/api/c/<Code>` bleibt dem Türschild vorbehalten.
