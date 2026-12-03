# Vertrag: Adresse des Etagendisplays

`/display/floor#token=<Token>[&interval=<5–60>][&refresh=<5–300>]`

- Alles hinter `#` wird vom Browser nie an einen Server gesendet.
- `refresh`: Sekunden zwischen Datenabrufen; Standard 60; Werte außerhalb 5–300 werden geklemmt; ungültige Werte werden ignoriert.
- `interval`: Sekunden je Seite; unverändert; unabhängig von `refresh`.
- Beispiel: `https://raumlotse.example.org/display/floor#token=…&refresh=15`

Server-API: unverändert (siehe `specs/027-floor-display/contracts/floor-display-api.yaml`). Bei 429 liefert der Server `Retry-After` (Sekunden); das Display beachtet es bis höchstens 300 s.

## Rate-Limit je Client-Adresse (Standard 30/Minute)

| `refresh` | Abrufe/Minute je Display | Displays je Adresse |
|---|---|---|
| 5 s | 12 | 2 |
| 10 s | 6 | 5 |
| 15 s | 4 | 7 |
| 30 s | 2 | 15 |
| 60 s | 1 | 30 |
