# Datenmodell: Anzeige-Einstellungen

Keine persistenten Daten. Die Einstellungen leben im URL-Fragment des Displays.

| Feld | Typ | Gültig | Standard | Bemerkung |
|---|---|---|---|---|
| `token` | Text | nicht leer | – | unverändert |
| `interval` | ganze Zahl (s) | 5–60 (geklemmt) | 12 | Seitenwechsel, unverändert |
| `refresh` | ganze Zahl (s) | 5–300 (geklemmt) | 60 | Datenabruf, neu |

`DisplayAddress` (Frontend) wird um `refreshSeconds: number` erweitert.

**Regeln `refresh`**: nur Ziffernfolge gültig; <5 → 5; >300 → 300; fehlt/leer/nicht numerisch/Dezimal/negativ → 60.

**Wartezeit nach Abruf**: Erfolg oder Netzfehler → `refresh`; 429 → `min(300, max(refresh, Retry-After))`; 401 → wie bisher (Anzeige verworfen, Abruf läuft weiter mit `refresh`).
