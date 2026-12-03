# Research: Aktualisierungsintervall per URL-Parameter

## Entscheidungen

1. **Timer-Strategie** – *Entscheidung*: Rekursive `setTimeout`-Kette, die nach jedem Abruf (Erfolg oder Fehler) den nächsten Zeitpunkt plant. *Begründung*: Nach 429 muss die Wartezeit `max(refresh, Retry-After)` betragen; mit `setInterval` nicht sauber möglich. *Verworfen*: `setInterval` mit Pausenflag (komplizierter), Backoff bei Netzfehlern (Spec verlangt unverändertes Intervall).
2. **Planung ab Abrufende vs. fester Takt** – *Entscheidung*: Nächster Abruf `refresh` Sekunden nach Abschluss des vorherigen. *Begründung*: Verhindert überlappende Abrufe bei langsamem Netz und ist nie schneller als `refresh`. Bei Standard 60 s ergibt sich nur eine Verschiebung um die Antwortzeit.
3. **Retry-After** – `ApiError.retryAfterSeconds` existiert bereits (Header oder Problem-Body). Wartezeit = `min(300, max(refresh, retryAfter))`; ohne Wert gilt `refresh`. Obergrenze 300 s entschieden.
4. **Parsing** – Gleiche Stelle wie `interval` (`parseFragment`). Nur ganze Zahlen (`/^\d+$/`) sind gültig; Werte <5 → 5, >300 → 300; alles andere (leer, Text, Dezimal, negativ) → 60. Erster Wert gilt bei Duplikaten (`URLSearchParams.get`).
5. **Rate-Limit** – Backend: `display.rate-limit-per-minute` (Standard 30) je Client-Adresse in `DisplayRequestGuard`. Einzelnes Display bei 5 s: 12/min. Anzahl Displays je Adresse = ⌊30 ÷ (60 ÷ refresh)⌋: 5 s → 2, 10 s → 5, 15 s → 7, 30 s → 15, 60 s → 30, 300 s → 150. Nur Doku, keine Backend-Änderung. Hinweis: Abrufe anderer Display-Arten (Türschild) und fehlgeschlagene Anmeldungen derselben Adresse zählen ggf. mit; beim Einrichten Reserve lassen.
6. **Admin-Dialog** – unverändert (entschieden).
7. **Hintergrund-Tab** – keine Logik; Browser-Drosselung wird akzeptiert.
