# Implementation Plan: Etagendisplay – Aktualisierungsintervall per URL-Parameter

**Branch**: `030-floor-display-refresh-param` | **Date**: 2026-12-03 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/030-floor-display-refresh-param/spec.md`

## Summary

Das Etagendisplay erhält den URL-Fragment-Parameter `refresh` (Sekunden, 5–300, Standard 60). `parseFragment` liefert zusätzlich `refreshSeconds`; `useFloorDisplayFeed` ersetzt das feste `setInterval` durch eine selbst geplante Abfolge (`setTimeout`), damit nach einem 429 das `Retry-After` des Servers eingehalten werden kann (auf 300 s begrenzt). Netzfehler verkürzen das Intervall nicht. Backend, Token, Admin-Dialog und Türschild bleiben unverändert; Doku wird ergänzt.

## Technical Context

**Language/Version**: TypeScript (strict), React, Vite; Backend Java 21 / Spring Boot (unverändert)

**Primary Dependencies**: React Router (`useLocation`), vorhandener `ApiError` mit `retryAfterSeconds`

**Storage**: N/A

**Testing**: Vitest + Testing Library (Fake-Timer), vorhandene Tests in `useFloorDisplayFeed.test.tsx` und `floorDisplayLogic.test.ts`

**Target Platform**: Kiosk-Browser (Monitor, E-Paper-Browser)

**Project Type**: Webanwendung (Frontend-Änderung + Doku)

**Performance Goals**: höchstens 12 Abrufe/Minute je Display (bei `refresh=5`), Standardlimit 30/Minute je Client-Adresse

**Constraints**: Parameter nur im Fragment; keine Sichtbarkeitslogik; kein Wiederholsturm

**Scale/Scope**: 4 Dateien Code (Logik, Hook, Page, Tests) + 2–3 Doku-Dateien

## Constitution Check

| Prinzip | Bewertung |
|---|---|
| I. Test-First | Erfüllt: Tests für Parser, Intervall, Netzfehler, 429 werden vor der Implementierung geschrieben (siehe quickstart). |
| II. Typisiert/konsistent | Erfüllt: TypeScript strict, bestehende Muster (`parseFragment`, `ApiError`). |
| III. Contract-First | Erfüllt: Keine API-Änderung; Adress-Vertrag in `contracts/display-address.md`. |
| IV. Sicher/datensparsam | Erfüllt: Parameter im Fragment, kein Token-/Autorisierungseingriff; Eingabe wird validiert. |
| V. Einfachheit | Erfüllt: Keine neue Abstraktion; `setTimeout`-Kette statt `setInterval` ist nötig für `Retry-After`. |

Gate bestanden, keine Abweichungen. Nach Phase 1 erneut geprüft: unverändert bestanden.

## Project Structure

### Documentation (this feature)

```text
specs/030-floor-display-refresh-param/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/display-address.md
└── tasks.md             # /speckit-tasks
```

### Source Code (repository root)

```text
frontend/src/
├── components/FloorDisplay/floorDisplayLogic.ts       # parseFragment: refreshSeconds, Konstanten
├── components/FloorDisplay/floorDisplayLogic.test.ts  # Parser-Tests
├── pages/useFloorDisplayFeed.ts                       # Intervall als Parameter, Timeout-Kette, Retry-After
├── pages/useFloorDisplayFeed.test.tsx                 # Fake-Timer-Tests: Intervall, Netzfehler, 429
└── pages/FloorDisplayPage.tsx                         # refreshSeconds an den Hook weiterreichen
docs/ETAGENDISPLAY-EINRICHTUNG.md                      # refresh, Grenzen, Beispiel, Rate-Limit-Tabelle
README.md                                              # nur falls `interval` vorkommt (derzeit nicht)
```

**Structure Decision**: Bestehende Webanwendung; nur Frontend und Doku. Kein Backend-Eingriff.

## Complexity Tracking

Keine Verstöße.
