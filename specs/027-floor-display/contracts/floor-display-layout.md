# Layout-Vertrag: Etagen-Display (Webseite)

Quelle: Board „Etagenanzeige“ (Design-Canvas „Raumlotse Designsystem“), 1920×1080 als Referenz; die Seite ist fluide (Monitor 1280×720 bis 1920×1080, Tablet quer/hoch). Farben und Schrift **nur aus Design-Tokens** (`pages.rules.test.ts`), keine rohen Farbwerte.

## Aufbau
1. **Kopf**: links „HAUS A“ (klein, Mono, gesperrt) und Etage groß (Serif); rechts Uhrzeit (groß, Mono) und Datum (z. B. „DIENSTAG, 6. OKTOBER 2026“). Doppelte Linie darunter.
2. **Spaltenkopf** (`aria-hidden`, Tabelle hat echte Kopfzellen): `WEG · ENTFERNUNG · LAUFZEIT | RAUM | JETZT | ALS NÄCHSTES`. Ohne Wegangaben (Status ≠ OK, kein Standort) entfällt die erste Spalte.
3. **Zeilen** (Liste/Tabelle, stabile Höhe je Zeile): 
   - Weg: Pfeil (←↖↑↗→↘↓↙ gemäß 8 Sektoren) + Richtungswort („links“, „vorne links“, „geradeaus“, „vorne rechts“, „rechts“, „hinten rechts“, „hinter Ihnen“, „hinten links“) + „14 m · ca. 15 Sek.“ (ab 60 s „ca. 2 Min.“; unter 1 m „direkt hier“); ohne Angabe: „–“ mit unsichtbarem Text „keine Wegangabe“.
   - Raum: Name groß (Serif).
   - JETZT: Zustandsmarke (belegt = Muster + Farbe, frei = Fläche; zusätzlich Text), Titel (oder „belegt“ ohne Titel / „frei“), Unterzeile „bis HH:MM“; **Jetzt-Marke** betont die laufende Veranstaltung.
   - ALS NÄCHSTES: Startzeit groß (Mono), Titel, Unterzeile „bis HH:MM“; ohne Eintrag „heute keine weitere Veranstaltung“.
4. **Fuß**: links „Stand HH:MM“ (letzter erfolgreicher Abruf) und bei Fehler „Verbindung unterbrochen“ (dezent, aber lesbar); rechts „Seite n von m“ (nur bei m > 1).

## Verhalten
- Zeilenanzahl je Seite = `floor(Listenhöhe / Mindestzeilenhöhe)`, mindestens 1; Seiten gleichmäßig gefüllt; Reihenfolge natürlich nach Raumname.
- Seitenwechsel: Standard 12 s (`interval` im Fragment, 5–60); Überblendung 300 ms nur ohne `prefers-reduced-motion`.
- Titel: bis zu zwei Zeilen, danach „…“; voller Titel per `title`/visuell verstecktem Text.
- Aktualisierung 60 s; Seitenindex bleibt (geklemmt), Uhr lokal.
- Zustände: Laden, „Kein Zugangstoken in der Adresse.“, „Nicht berechtigt“ (mit Kurzanleitung, Daten entfernt, Abruf läuft weiter), „Auf dieser Etage sind keine Räume eingetragen“, Verbindung unterbrochen.
- Keine Bedienelemente, keine Links; `main` mit `h1` (Etage), Tabelle mit `caption` (visuell versteckt); Seitenwechsel nicht als `aria-live` (kein ständiges Vorlesen), nur der Hinweis „Verbindung unterbrochen“ ist `role="status"`.
- Kontrast ≥ 4,5 : 1 (große Schrift ≥ 3 : 1) für Text/Hintergrund; Richtungen nie nur als Pfeil.

## Nicht enthalten
Treppe/Aufzug-Zeilen, QR-Code, Veranstaltungsart, Bedienung.
