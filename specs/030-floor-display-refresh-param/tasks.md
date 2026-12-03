---
description: "Tasks for feature 030 – Etagendisplay: Aktualisierungsintervall per URL-Parameter"
---

# Tasks: Etagendisplay – Aktualisierungsintervall per URL-Parameter

**Input**: `specs/030-floor-display-refresh-param/` (plan.md, spec.md, research.md, data-model.md, contracts/display-address.md, quickstart.md)

**Tests**: Pflicht (Verfassung I, Test zuerst): Jede Umsetzungsaufgabe wird von einer fehlschlagenden Testaufgabe eingeleitet. Befehle: `cd frontend && npx vitest run && npx tsc -b && npx eslint .`

**Pfade**: Frontend `frontend/src/` (`F/`). Oberfläche und Doku auf Deutsch.

**Bestandsschutz**: Kein Backend-Eingriff; keine Änderung an Token, Autorisierung, ausgelieferten Daten, Admin-Dialog, Türschild (TRMNL), `interval`-Verhalten. Bestehende Tests bleiben grün (außer der unten genannten Erweiterung von `toEqual`).

## Phase 1: Setup

- [X] T001 Prüfen, dass `git branch --show-current` = `030-floor-display-refresh-param`; Grundlinie `cd frontend && npx vitest run && npx tsc -b && npx eslint .` ausführen und Ergebnis festhalten

## Phase 2: Foundational

- [X] T002 [P] Konstanten ergänzen in `F/components/FloorDisplay/floorDisplayLogic.ts`: `DEFAULT_REFRESH_SECONDS = 60`, `MIN_REFRESH_SECONDS = 5`, `MAX_REFRESH_SECONDS = 300`, `MAX_RETRY_AFTER_SECONDS = 300` (Quelle: data-model.md, research.md Punkt 3)

## Phase 3: User Story 1 – Aktualisierungsfrequenz je Display wählen (P1) 🎯 MVP

**Ziel**: `&refresh=15` lässt das Display alle 15 s nachladen; ohne Parameter 60 s; `interval` unabhängig.
**Unabhängiger Test**: `useFloorDisplayFeed` mit Intervall 15 s und Fake-Timer lädt nach 15 s, nicht nach 14 s.

- [X] T003 [US1] Fehlschlagende Parser-Tests in `F/components/FloorDisplay/floorDisplayLogic.test.ts`: `#token=t` → `refreshSeconds` 60; `#token=t&refresh=15` → 15; kombiniert mit `interval=20` in beiden Reihenfolgen → `intervalSeconds` 20 und `refreshSeconds` 15 unabhängig; bestehenden `toEqual`-Test (Zeile mit `interval=20`) um `refreshSeconds: 60` erweitern
- [X] T004 [US1] Fehlschlagende Hook-Tests in `F/pages/useFloorDisplayFeed.test.tsx`: mit `refreshSeconds` 15 erfolgt der zweite Abruf nach 15 000 ms (nicht nach 14 999 ms); ohne Angabe nach 60 000 ms; die angezeigte Seite/der letzte Stand bleibt beim Nachladen erhalten; bestehende Tests rufen den Hook weiter mit `FLOOR_REFRESH_MS` bzw. Standard auf (Export `FLOOR_REFRESH_MS = 60_000` bleibt)
- [X] T005 [US1] `parseFragment` in `F/components/FloorDisplay/floorDisplayLogic.ts` um `refreshSeconds` erweitern (Typ `DisplayAddress` ergänzen); zunächst nur: fehlt → 60, gültige ganze Zahl im Bereich → Wert
- [X] T006 [US1] `F/pages/useFloorDisplayFeed.ts`: dritten Parameter `refreshSeconds = FLOOR_REFRESH_MS / 1000` ergänzen; `setInterval` durch eine `setTimeout`-Kette ersetzen, die den nächsten Abruf `refreshSeconds` nach Abschluss des vorherigen plant (Erfolg und Fehler); Aufräumen (`ignore`, `clearTimeout`) beim Wechsel von `key` und `refreshSeconds` (Abhängigkeitsliste ergänzen)
- [X] T007 [US1] `F/pages/FloorDisplayPage.tsx`: `refreshSeconds` aus `parseFragment` an `useFloorDisplayFeed` übergeben; Kommentar um `&refresh=15` ergänzen

**Checkpoint**: T003–T007 grün; Display mit `refresh=15` lädt alle 15 s.

## Phase 4: User Story 2 – Ungültige Werte werden abgefangen (P2)

**Ziel**: Jede Eingabe ergibt ein Intervall zwischen 5 und 300 s.
**Unabhängiger Test**: Parser-Tabelle (it.each).

- [X] T008 [US2] Fehlschlagende Tests in `F/components/FloorDisplay/floorDisplayLogic.test.ts` (it.each): `refresh=1` → 5; `refresh=5` → 5; `refresh=300` → 300; `refresh=9999` → 300; `refresh=abc`, `refresh=` (leer), `refresh=7.5`, `refresh=-3`, `refresh=1e2` → 60; doppeltes `refresh` → erster Wert; Token unverändert getrimmt
- [X] T009 [US2] `parseFragment` vervollständigen: nur Ziffernfolge (`/^\d+$/`) gültig, dann auf `MIN_REFRESH_SECONDS`…`MAX_REFRESH_SECONDS` klemmen; sonst `DEFAULT_REFRESH_SECONDS`

## Phase 5: User Story 3 – Robustes Verhalten bei Störungen (P2)

**Ziel**: Netzfehler und 429 verschärfen die Last nicht.
**Unabhängiger Test**: Fake-Timer mit fehlschlagendem `load`.

- [X] T010 [US3] Fehlschlagende Tests in `F/pages/useFloorDisplayFeed.test.tsx`: (a) Netzfehler bei `refresh=15` → letzter Stand bleibt, `offline: true`, genau ein weiterer Abruf nach 15 s, kein Abruf davor (kein Wiederholsturm); (b) `ApiError(429)` mit `retryAfterSeconds` 90 → nächster Abruf nach 90 s, danach wieder 15 s; (c) 429 ohne `retryAfterSeconds` → nächster Abruf nach `refresh`; (d) `retryAfterSeconds` 20 bei `refresh=60` → 60 s (nie kürzer als `refresh`); (e) `retryAfterSeconds` 1000 → 300 s; (f) 401 verwirft die Anzeige wie bisher und der Abruf läuft im Intervall weiter
- [X] T011 [US3] `F/pages/useFloorDisplayFeed.ts`: nach Fehlschlag Wartezeit = bei `ApiError` mit Status 429 `min(MAX_RETRY_AFTER_SECONDS, max(refreshSeconds, retryAfterSeconds ?? 0))`, sonst `refreshSeconds`; keine neue Sichtbarkeitslogik

## Phase 6: User Story 4 – Dokumentation (P3)

**Ziel**: Anleitung beschreibt `refresh` und das Rate-Limit.
**Unabhängiger Test**: Sichtprüfung gemäß quickstart.md; Suche nach `refresh` in Doku.

- [X] T012 [P] [US4] `docs/ETAGENDISPLAY-EINRICHTUNG.md` (Zeile mit `interval=15`): Absatz zu `refresh` ergänzen – Sekunden zwischen Datenabrufen, Standard 60, Bereich 5–300 (außerhalb geklemmt, ungültig → Standard), Beispiel `…#token=…&refresh=15`, unabhängig von `interval`, Kombination `…#token=…&interval=12&refresh=15`; Tabelle „Displays je Adresse“ aus `contracts/display-address.md` (5 s → 2, 10 s → 5, 15 s → 7, 30 s → 15, 60 s → 30); Hinweis auf `DISPLAY_RATE_LIMIT_PER_MINUTE`, Reserve für andere Abrufe derselben Adresse, Verhalten bei 429 (Display wartet mindestens `Retry-After`, höchstens 300 s); Fehlerbehebungstabelle um „Zu viele Anfragen (429)“ ergänzen, falls vorhanden
- [X] T013 [P] [US4] `README.md` und Hilfetexte (`grep -rn "interval" README.md docs frontend/src --include=*.md --include=*.tsx` ohne Tests): nur ergänzen, wo `interval` vorkommt; sonst keine Änderung und Befund im PR festhalten

## Phase 7: Polish

- [X] T014 `cd frontend && npx vitest run && npx tsc -b && npx eslint .` vollständig grün; Ergebnis mit der Grundlinie aus T001 vergleichen
- [ ] T015 Manuelle Prüfung nach `quickstart.md` (Abruftakt im Netzwerk-Tab bei `refresh=15`, ohne Parameter 60 s, `refresh=1` → 5 s, `refresh=abc` → 60 s); Ergebnis in der PR-Notiz festhalten

## Abhängigkeiten

- T001 → T002 → US1 (T003/T004 parallel → T005 → T006 → T007)
- US2 (T008 → T009) baut auf T005 auf; US3 (T010 → T011) baut auf T006 auf; US2 und US3 sind untereinander unabhängig
- US4 (T012, T013) unabhängig vom Code, kann parallel laufen; Polish zuletzt

## Parallel-Beispiele

- T003 und T004 (verschiedene Testdateien)
- T012 und T013 (verschiedene Dokumente), auch parallel zu US1–US3

## Umsetzungsstrategie

MVP = Phase 1–3 (US1): `refresh` mit gültigen Werten. Danach US2 (Absicherung), US3 (Fehlerverhalten), US4 (Doku), Polish. Pro Phase committen.
