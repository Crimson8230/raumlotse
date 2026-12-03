# Raumlotse – Designumstellung „Papier & Tinte“

Stand: 2026-10-14 · `dev` auf `3b9a5e3` (Features 012–019 gemergt)

Entscheidungen E1–E3 stehen in Abschnitt 6. Die Altlasten aus Feature 013 und der Systemdokumentation (früher Abschnitt 7) liegen in [`OFFENE-PUNKTE-013.md`](OFFENE-PUNKTE-013.md).

## 1. Design-Referenz

- **Design-Canvas (privat, nur Besitzer; Freigabe über das Share-Menü der Seite):**
  https://claude.ai/artifact/AhfkTxZQh4Qw3EEiSLaYs6
- **Inhalt des Canvas (7 Boards):** Designsystem (Prinzipien, Farben, Schrift, Zustandssprache, Bausteine, Wegweiser, Zugänglichkeit, Informationsrang) · Studierende (Desktop) · Telefon · Lektorat (Raum buchen) · Administration (Modus aktiv, Häuser & Stockwerke) · Türschild 800×480 · Etagenanzeige 1920×1080.
- **Grundidee:** E-Paper-Anmutung. Papiergrau, Tinte, Haarlinien; Zustände als *Muster + Wort* (frei = leer, belegt = Schraffur, meine = volle Tinte, jetzt = blaue Linie, gesperrt = gepunktet), zarte Tönungen nur als Stütze. Administrationsmodus = invertierte Leiste.
- **Wichtige Werte:** Papier `#E7E5DD`, Papier hell `#F0EEE8`, Tinte `#161614`, Tinte 2 `#47463F`, Haarlinie `#B4B1A5`, Lotsenblau `#1B3796`, Siegelrot `#862215`, Frei-Ton `#CFE1C6`, Belegt-Ton `#EBCB92`. Schrift: Literata (Titel, Raumnamen), Atkinson Hyperlegible (Oberfläche), IBM Plex Mono (Zeiten, Zahlen). Text ≥ 7 : 1 (WCAG AAA), Zielgröße 44 px.
- Die Boards sind statische Entwürfe: Werte, Muster und Struktur übernehmen, nicht das Markup kopieren.

## 2. Umstellungsplan

| Schicht | Inhalt | Status |
|---|---|---|
| **1 – Tokens, Schriften, globale Stile** | Tokens in `src/index.css`, lokale Schriften (`@fontsource`), eckige Elemente, 44-px-Ziele, invertierte Admin-Leiste, Badges als Muster + Wort, Komponenten-CSS ohne feste Farben | **erledigt** (Commit `style(frontend)`), im Browser per Screenshots geprüft |
| **Übersetzung ins Deutsche** | Frontend-Texte, Statuslabels (`utils/labels.ts`), Backend-Meldungen, Validierungs-Locale | **erledigt** |
| **2 – Gemeinsame Bausteine** | `src/components/ui/`: Strip/StatusDot, Chip, Field, ErrorMessage, SkipLink, DataList, DataTable, Wegweiser, je mit Vitest-Test | **erledigt** (Feature 018; Sichtprüfung im Browser erledigt) |
| **3 – Seiten umbauen** | siehe Abschnitt 3 | Teil 1 erledigt und gemergt (Feature 019: Sprunglink, Raumzeile mit Streifen, Fehlermuster, Tabellen, Typografie; Sichtprüfung erledigt); Teil 2 erledigt (Feature 020: Raumdetail im Lektorat-Layout, Serif/Mono in Textzeilen, Listen auf `DataList`, Fußzeile mit Hilfeseite, C2, axe-Suite; Browserprüfung siehe `specs/020-pages-paper-ink-part-2/checklists/visual-review.md` offen); Rest siehe Abschnitt 3 |
| **4 – Neue Funktionen** | siehe Abschnitt 4 | offen, je ein eigener Spec-Kit-Durchlauf |

Reihenfolge-Empfehlung: Rest von Schicht 3 (Teil 2) → Schicht 4 pro Funktion (Veranstaltungstitel und Stockwerk-Reihenfolge zuerst).

## 3. Offene Punkte Schicht 3 (Seiten)

Erledigt mit Feature 019 (Teil 1): Sprunglink und `id="inhalt"` an allen `<main>`; Raumliste als Zeile mit Streifen, „Jetzt“-Marke, einer Hauptaktion und Gruppe „Verwalten“; Fehlermuster (Symbol + „Fehler:“ + Text) und Feldlabels statt technischer Feldnamen; Tabellen über `DataTable`; Zeiten in Mono, Raumnamen in Serif (soweit nicht in zusammengesetzten Textzeilen); `.btn-primary` für die Hauptaktionen; Navigation im Administrationsmodus mit nicht umbrechendem Indikator.

Erledigt mit Feature 020 (Teil 2): Raumdetail nach Lektorat-Board („Meine Buchungen“, Belegungen des Tages, „Raum auf einen Blick“, Formular rechts, „Weitere Reservierungen“ für Verwaltende); Serif/Mono in zusammengesetzten Zeilen der Auslastungsseite; Katalog-, Benutzer- und Belegungslisten auf `DataList`; Fußzeile mit Hilfelink und statischer Seite `/hilfe`; Pflichtfeld-Hinweis in allen Formularen; Statusmarken ohne gesperrte Großbuchstaben; axe-Suite (`src/a11y.test.tsx`, ohne Kontrast) und Regeltest für `prefers-reduced-motion`.

Noch offen:

- Browserprüfung der Teile 019/020 nach `checklists/visual-review.md`: Raumdetail bei 1280/360 px, Kontraste, `prefers-reduced-motion`, Windows-Kontrastmodus.
- Navigation: Ob die Leiste im Administrationsmodus bei 1280 px mit allen Rechten in **eine** Zeile passt, ist im Browser zu prüfen (zehn Links plus Indikator und Schalter sind rechnerisch zu breit; der Block bricht kontrolliert in eine zweite Zeile).
- Studierenden-Ansicht: bisher gemeinsame Ansicht mit dem Lektorat; Design sieht Veranstaltung + Ort statt Plätze/Ausstattung vor (hängt an Abschnitt 4).
- Standorte/Admin: Master-Detail (Häuser links, Stockwerke rechts mit Pfeil-Buttons zum Sortieren), Formulare „Haus bearbeiten“ / „Stockwerk bearbeiten“, Spalte „Zugang“ in der Raumtabelle (hängt an Abschnitt 4: Stockwerk-Reihenfolge).
- Raumnummer als eigenes Feld der Raumzeile: `Room` hat keine Nummer, der Name trägt sie.
- Zugang als Freitext („Raum auf einen Blick“ zeigt nur Barrierefreiheit, Aufzug, Ebene): braucht ein Feld im Backend.
- Kontaktadresse der Hilfeseite: Platzhalter `HELP_CONTACT` in `frontend/src/pages/helpContent.ts` vor dem Betrieb setzen; `/hilfe` zeigt für Angemeldete die Hauptnavigation, für Anonyme nicht.

## 4. Offene Punkte Schicht 4 (neue Funktionen, noch nicht im Backend/Spec)

| Im Design | Fehlt | Nötig |
|---|---|---|
| Veranstaltungstitel (Studierende, Türschild, Etagenanzeige, Buchungsformular „Veranstaltung“) | Feld und öffentliche Anzeige | **Spec-Änderung** (widerspricht Annahme A3 aus Feature 013: Fremde sehen nur Zeitfenster; **entschieden: E1, öffentlich**), neues Feld an `Reservation`, Redaktionsregel, Formularfeld mit Hinweis „öffentlich, keine Personennamen“ |
| Stockwerk-Reihenfolge | Positionsfeld pro Stockwerk | neue Spalte + Migration, Verschiebe-Endpunkt, Sortierung überall |
| Haus-/Stockwerk-Editor | nur Katalog-Komponente | Master-Detail im Frontend (Aufzug und `groundFloor` gibt es bereits) |
| Etagenanzeige, Türschild | Etagenanzeige und Einmalcode-Anmeldung (aus Spec 012 verschoben), Richtung/Entfernung/Laufzeit. Das Türschild-Display existiert (`/rooms/:roomId/display`, Feature 005) und muss nur umgestellt werden. Der Veranstaltungstitel auf dem Türschild kommt mit Feature 022; das optische Redesign des Schilds bleibt ein späteres Feature (Entscheidung 2026-10-14). | eigene Features; Entfernungen aus Kartendaten (012, gemergt) oder manueller Pflege |
| Studierenden-Suche nach Veranstaltung | Suche über den Titel | hängt am Veranstaltungstitel; eigenes Feature nach 022 (Entscheidung 2026-10-14: nicht Teil von 022) |

## 5. Offene Entwurfs- und Barrierefreiheits-Punkte (aus dem Review)

Zum Stand: Der Review zu WCAG 2.2 wurde teilweise umgesetzt (A1–A10, C1, B3, B5, C5 im Canvas und in Teilen im Frontend). Offen:

- ~~**B1** Konsistenter Hilfe-/Kontakt-Link im Footer (WCAG 3.2.6).~~ Erledigt mit Feature 020 (Fußzeile, `/hilfe`).
- **B2** Anmeldung nach Barrierefreiheits-Regeln entwerfen (Paste erlaubt, Passwortmanager, kein Rätsel; 3.3.8). Hinweis: Das Login existiert, ist aber nicht als Board entworfen.
- **B4** Karten-Entwurf mit sichtbarer Alternative zum Ziehen (2.5.7); im Frontend gibt es Pfeiltasten. Die Karte (Feature 012) ist gemergt.
- ~~**C2** 12-px-Beschriftungen in Großbuchstaben mit Sperrung auf ≥ 14 px ohne starke Sperrung.~~ Erledigt mit Feature 020 (Regeltest).
- **C3** Schalter „Muster aus / dezent“ gegen Mustermüdigkeit (flächige Alternative).
- **C4** `prefers-reduced-motion`: in `index.css` umgesetzt und per Regeltest abgesichert (Feature 020); im Browser noch zu prüfen.
- Wirkung im Windows-Kontrastmodus (`forced-colors`) ist nur theoretisch abgesichert (`.strip`-Klasse), nicht am echten System geprüft.

## 6. Fachliche Entscheidungen

Entschieden am 2026-10-14:

1. **Rollen (E2): Buchen nur für Lehrende.** Das Design trennt Studierende (ansehen) und Lehrende (buchen). Bisher darf im Backend jeder angemeldete Nutzer buchen (Annahme A1/A9 in Feature 013). Es braucht daher eine eigene Spec, die Buchen auf Lehrende beschränkt. Zu klären bleibt, wie `ADMIN` und die Rollen aus Feature 015 dazu passen und welche Rolle Lehrende technisch sind.
2. **Veranstaltungstitel (E1): öffentlich.** Fremde sehen künftig den Titel zusätzlich zum Zeitfenster. Umsetzung als Feature 022: Pflichtfeld bei neuen und bearbeiteten Buchungen (Altdaten leer, kein Default), Moderation über das Recht `OTHER_RESERVATION_MANAGE` (ersetzen, nicht leeren), Titel auch bei abgesagten/verfallenen Reservierungen in Historie und Verwaltung, Anzeige auf dem Türschild; Suche und Schild-Redesign später. Das hebt Annahme A3 aus Feature 013 auf und braucht eine Spec-Änderung samt Redaktionsregel. Das Buchungsformular erhält den Hinweis „öffentlich, keine Personennamen“. **Umgesetzt mit Feature 022** (`specs/022-public-event-title`).
3. **Ausstattungsnamen (E3): neue Migration.** „Projector“ und „Whiteboard“ stammen aus `V3__create_equipment_type_tables.sql` und sind englisch. `V3` wird nicht geändert, die Umbenennung erfolgt in einer neuen Migration.

Noch offen:

4. **Kurze sichtbare Button-Texte** mit langem `aria-label` wurden in den Katalogen umgesetzt; die Begriffe („Einchecken“, „Verfallen lassen“, …) sind ein Vorschlag und leicht änderbar.

## 7. Altlasten aus Feature 013 und Systemdokumentation

Ausgelagert nach [`OFFENE-PUNKTE-013.md`](OFFENE-PUNKTE-013.md), weil sie nicht zur Designumstellung gehören.

## 8. Technische Hinweise zur Umsetzung

- Neue Abhängigkeiten: `@fontsource/literata`, `@fontsource/atkinson-hyperlegible`, `@fontsource/ibm-plex-mono` (lokal gebündelt; Begründung im PR laut Constitution V).
- Veraltete Token-Aliase in `index.css` (`--color-success`, `--color-warning`, `--color-info`) bis alle Verwendungen umgestellt sind; nicht für neuen Code.
- Test-First gilt auch für die Bausteine (Constitution I).
- Beim Umbau der Seiten brechen Tests, die Texte und Rollen prüfen; Zeit zum Anpassen einplanen.


## Türschild (Feature 026)

Das Türschild ist nach dem Board „Türschild · E-Paper 800×480“ umgesetzt (Spec `specs/026-trmnl-display-token`): Kopfzeile Haus · Stockwerk, großer Raumname mit QR-Code rechts, Block „JETZT“, „Danach“, Tagesverlauf 08–20 Uhr mit Schraffur, Nachbarstreifen links und rechts. Abweichungen vom Board: keine Uhrzeit, kein Datum, keine „Jetzt“-Marke und keine „Stand“-Zeile (Strom sparen, Bild ändert sich nur mit Inhalt); kein Veranstaltungstyp (Feature 022 liefert nur den Titel). Vorschau und E-Ink-Bild entstehen aus denselben Daten (React bzw. Java2D, Layout-Regeln in `specs/026-trmnl-display-token/contracts/door-sign-layout.md`).
