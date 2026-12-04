# 031 Alternative Räume bei Terminkonflikt

Wird eine Buchung mit `ROOM_UNAVAILABLE` (409) abgelehnt, schlägt die Reservierungsmaske bis zu drei andere Räume vor,
die im gewünschten Zeitraum frei sind und für die Teilnehmerzahl ausreichen (`GET /api/rooms/search?from&to&minPersons`).
Räume im selben Gebäude stehen zuerst. Ein Klick öffnet die Raumseite mit vorbelegtem Zeitraum (`?start=&end=`).
Gibt es keinen freien Raum, steht ein entsprechender Hinweis da. Nicht Teil: alternative Zeiten im selben Raum.
Kein Backend-Umbau; Fehlermeldung mit Zeitfenstern siehe Änderung zu `ROOM_UNAVAILABLE` (ReservationService).
