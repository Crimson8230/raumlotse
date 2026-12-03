# Data Model: Spontanbuchung mit direktem Check-in

**Keine Schema- oder Migrationsänderung.** `reservation.check_in_method` (`QR`, `NFC`, `MANUAL`) bleibt unverändert; „In-App“ = `MANUAL`.

## Neue Antwortstrukturen (nicht persistiert)

### SpontaneousBooking (Teil der Check-in-Vorschau)
| Feld | Typ | Bedeutung |
|---|---|---|
| `free` | boolean | Keine ACTIVE/laufende RESERVED-Buchung deckt „jetzt“ ab |
| `busyUntil` | Instant? | Ende der laufenden Belegung, nur wenn `free=false` |
| `bookable` | boolean | `free` und bis zum Vorschlagsende bleibt mindestens eine Minute |
| `suggestedStart` | Instant? | Nächste volle Minute nach `now` (nur bei `bookable`) |
| `suggestedEnd` | Instant? | `min(suggestedStart + 60 min, Beginn der nächsten Buchung)` (nur bei `bookable`) |

Keine Namen, Titel oder IDs fremder Buchungen.

### ReservationCheckInState
| Feld | Typ | Bedeutung |
|---|---|---|
| `canCheckInNow` | boolean | Fenster offen und Raum nicht anderweitig belegt |
| `opensAt` | Instant? | Wann Check-in möglich wird (wenn nicht jetzt) |
| `detail` | String? | Deutscher Hinweistext (wie `activate`-Konflikt) |

## Regeln
- `bookable=false` bei `free=false` oder wenn die nächste Buchung zu/vor `suggestedStart` beginnt.
- `canCheckInNow` nutzt `CheckInWindow.timeOpen/occupiedUntil/missed` wie `activateReservation`.
- Zugriff auf `ReservationCheckInState` nur für Buchende und Admins (`ReservationAccessPolicy.canManage`).
