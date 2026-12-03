package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.Reservation;
import at.mci.igp.raumlotse.domain.ReservationStatus;
import at.mci.igp.raumlotse.domain.Room;
import at.mci.igp.raumlotse.exception.NotFoundException;
import at.mci.igp.raumlotse.dto.DoorSignResponse;
import at.mci.igp.raumlotse.dto.NeighborEntryResponse;
import at.mci.igp.raumlotse.repository.ReservationRepository;
import at.mci.igp.raumlotse.repository.RoomRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Door-sign data of one room (feature 026): the current and the next event with their public titles (022), the busy
 * periods of the day, the neighbors left and right (024) and the short check-in link. Never contains personal data.
 */
@Service
public class DoorSignService {

    static final LocalTime DAY_START = LocalTime.of(8, 0);
    static final LocalTime DAY_END = LocalTime.of(20, 0);
    private static final Duration LOOKAHEAD = Duration.ofHours(24);

    private final RoomRepository rooms;
    private final ReservationRepository reservations;
    private final RoutingService routing;
    private final RoomCheckInCodeService codes;
    private final Clock clock;
    private final ZoneId zone;
    private final String publicBaseUrl;

    public DoorSignService(RoomRepository rooms, ReservationRepository reservations, RoutingService routing,
            RoomCheckInCodeService codes, Clock clock, @Value("${display.zone:Europe/Berlin}") String zone,
            @Value("${app.public-base-url}") String publicBaseUrl) {
        this.rooms = rooms;
        this.reservations = reservations;
        this.routing = routing;
        this.codes = codes;
        this.clock = clock;
        this.zone = ZoneId.of(zone);
        this.publicBaseUrl = publicBaseUrl.endsWith("/") ? publicBaseUrl.substring(0, publicBaseUrl.length() - 1) : publicBaseUrl;
    }

    public DoorSignResponse build(UUID roomId) {
        return build(roomId, clock.instant());
    }

    @Transactional(readOnly = true)
    public DoorSignResponse build(UUID roomId, Instant now) {
        Room room = rooms.findById(roomId).orElseThrow(() -> new NotFoundException("Raum " + roomId + " nicht gefunden."));
        List<Reservation> upcoming = occupying(roomId, now, now.plus(LOOKAHEAD));

        Optional<Reservation> current = reservations.findCovering(roomId, now).stream()
                .min(Comparator.comparing(Reservation::getStartTime));
        Optional<Reservation> next = upcoming.stream().filter(r -> r.getStartTime().isAfter(now)).findFirst();

        LocalDate today = now.atZone(zone).toLocalDate();
        Instant dayStart = today.atTime(DAY_START).atZone(zone).toInstant();
        Instant dayEnd = today.atTime(DAY_END).atZone(zone).toInstant();
        List<DoorSignResponse.Busy> busy = new ArrayList<>();
        for (Reservation r : occupying(roomId, dayStart, dayEnd)) {
            Instant start = r.getStartTime().isBefore(dayStart) ? dayStart : r.getStartTime();
            Instant end = r.getEndTime().isAfter(dayEnd) ? dayEnd : r.getEndTime();
            if (start.isBefore(end)) {
                busy.add(new DoorSignResponse.Busy(start, end));
            }
        }

        Instant nextChange = null;
        for (Reservation r : upcoming) {
            for (Instant t : new Instant[] {r.getStartTime(), r.getEndTime()}) {
                if (t.isAfter(now) && (nextChange == null || t.isBefore(nextChange))) {
                    nextChange = t;
                }
            }
        }

        return new DoorSignResponse(
                room.getFloor().getBuilding().getName(),
                room.getFloor().getName(),
                new DoorSignResponse.RoomRef(room.getId(), room.getName()),
                current.map(r -> new DoorSignResponse.Event(r.getEventTitle(), r.getStartTime(), r.getEndTime())).orElse(null),
                next.map(r -> new DoorSignResponse.Next(r.getEventTitle(), r.getStartTime())).orElse(null),
                busy,
                neighbors(roomId, now),
                publicBaseUrl + "/api/c/" + codes.codeOf(roomId),
                nextChange);
    }

    /** Reservations that occupy the room (RESERVED or ACTIVE) and overlap [from, to], by start time. */
    private List<Reservation> occupying(UUID roomId, Instant from, Instant to) {
        return reservations
                .findByRoomIdAndEndTimeGreaterThanEqualAndStartTimeLessThanEqualOrderByStartTimeAsc(roomId, from, to).stream()
                .filter(r -> r.getStatus() == ReservationStatus.RESERVED || r.getStatus() == ReservationStatus.ACTIVE)
                .filter(r -> r.getEndTime().isAfter(from) && r.getStartTime().isBefore(to))
                .toList();
    }

    private DoorSignResponse.Neighbors neighbors(UUID roomId, Instant now) {
        var response = routing.neighbors(roomId);
        if (response == null || !response.available()) {
            return new DoorSignResponse.Neighbors(null, null);
        }
        return new DoorSignResponse.Neighbors(side(response.entries(), "LEFT", now), side(response.entries(), "RIGHT", now));
    }

    private DoorSignResponse.Neighbor side(List<NeighborEntryResponse> entries, String direction, Instant now) {
        return entries.stream()
                .filter(e -> direction.equals(e.direction()) && "ROOM".equals(e.kind()) && e.roomId() != null)
                .findFirst()
                .map(e -> neighbor(e, now))
                .orElse(null);
    }

    private DoorSignResponse.Neighbor neighbor(NeighborEntryResponse entry, Instant now) {
        List<Reservation> covering = reservations.findCovering(entry.roomId(), now);
        String status = covering.stream().anyMatch(r -> r.getStatus() == ReservationStatus.ACTIVE) ? "OCCUPIED"
                : covering.isEmpty() ? "AVAILABLE" : "RESERVED";
        String title = covering.stream().map(Reservation::getEventTitle).filter(t -> t != null).findFirst()
                .orElseGet(() -> occupying(entry.roomId(), now, now.plus(LOOKAHEAD)).stream()
                        .filter(r -> r.getStartTime().isAfter(now)).map(Reservation::getEventTitle)
                        .filter(t -> t != null).findFirst().orElse(null));
        return new DoorSignResponse.Neighbor(entry.name(), status, title);
    }
}
