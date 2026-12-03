# Quickstart: Validierung

## Automatisch (Test-First, Vitest)
```bash
cd frontend && npx vitest run src/components/FloorDisplay/floorDisplayLogic.test.ts src/pages/useFloorDisplayFeed.test.tsx
```
Erwartet (zuerst rot, dann grün):
- Parser: `refresh` fehlt → 60; `15` → 15; `1` → 5; `9999` → 300; `abc`, leer, `7.5` → 60; kombiniert mit `token` und `interval` in beliebiger Reihenfolge.
- Hook: Abruf im eingestellten Intervall (Fake-Timer, z. B. 15 s); Netzfehler behält Stand, `offline`, nächster Abruf erst nach `refresh`; 429 mit `retryAfterSeconds` 90 → nächster Abruf nach 90 s, danach wieder `refresh`; 429 ohne Wert → `refresh`; Retry-After > 300 → 300.
```bash
cd frontend && npm run lint && npm test
```

## Manuell
1. App starten, Zugang unter Administration → Etagen-Displays erzeugen.
2. `/display/floor#token=…&refresh=15` öffnen; im Netzwerk-Tab alle 15 s ein Abruf.
3. Buchung anlegen: erscheint nach ≤ 20 s.
4. Ohne `refresh`: Abruf alle 60 s. `refresh=1` → alle 5 s; `refresh=abc` → 60 s.
5. Doku `docs/ETAGENDISPLAY-EINRICHTUNG.md` enthält Standard, Grenzen, Beispiel, Rate-Limit-Tabelle.
