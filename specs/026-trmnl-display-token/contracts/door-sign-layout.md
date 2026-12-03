# Door-sign layout (shared by React screen and Java e-ink renderer)

Canvas 800×480, 2/4 gray levels, no color, no clock/date/"Stand".

| Area | Content | Rules |
|---|---|---|
| Header | house · floor | single line, ellipsis if too long |
| Title row (taller) | room name left, QR right | name shrinks stepwise (e.g. 56→48→40→32 px), then wraps to 2 lines, then ends with "…"; QR ≥ 4 px/module, quiet zone ≥ 2 modules, short link ≤ 45 chars (29 modules → ≥ 132 px) |
| JETZT block | label, event title, time range | title may wrap to 2 lines then "…"; no title → "Belegt"; no event → "Frei" |
| Danach | next event title + time range | one line, ellipsis |
| Day strip | 08:00–20:00, hour ticks | busy = hatching; free = empty; no now marker |
| Neighbor strips | left and right: arrow, name, status (Frei/Belegt/Reserviert, text + pattern), event title | display only |

Both implementations apply the same text-fitting order and use the same strings; golden tests (React DOM text, Java layout decisions) check them.
