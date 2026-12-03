package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.EntityStatus;
import at.mci.igp.raumlotse.domain.Floor;
import at.mci.igp.raumlotse.domain.FloorDisplay;
import at.mci.igp.raumlotse.domain.FloorDisplayPathAttachment;
import at.mci.igp.raumlotse.domain.FloorDisplayPlacement;
import at.mci.igp.raumlotse.domain.PathWaypoint;
import at.mci.igp.raumlotse.domain.Reservation;
import at.mci.igp.raumlotse.domain.ReservationStatus;
import at.mci.igp.raumlotse.domain.Room;
import at.mci.igp.raumlotse.dto.FloorDisplayFeedResponse;
import at.mci.igp.raumlotse.dto.FloorDisplayFeedResponse.EventSlot;
import at.mci.igp.raumlotse.dto.FloorDisplayFeedResponse.RoomEntry;
import at.mci.igp.raumlotse.exception.NotFoundException;
import at.mci.igp.raumlotse.repository.FloorDisplayPathAttachmentRepository;
import at.mci.igp.raumlotse.repository.FloorDisplayPlacementRepository;
import at.mci.igp.raumlotse.repository.FloorDisplayRepository;
import at.mci.igp.raumlotse.repository.FloorMapRepository;
import at.mci.igp.raumlotse.repository.FloorRepository;
import at.mci.igp.raumlotse.repository.PathWaypointRepository;
import at.mci.igp.raumlotse.repository.ReservationRepository;
import at.mci.igp.raumlotse.repository.RoomPlacementRepository;
import at.mci.igp.raumlotse.repository.RoomRepository;
import at.mci.igp.raumlotse.service.FloorDisplayWayfinder.Marker;
import at.mci.igp.raumlotse.service.FloorDisplayWayfinder.Origin;
import at.mci.igp.raumlotse.service.FloorDisplayWayfinder.Result;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Feed of a floor display (feature 027): all active rooms of the display's floor with status, current and next event
 * title (feature 022) and walking directions from the display's location (features 023/024). Never contains personal
 * data, and never anything of another floor.
 */
@Service
public class FloorDisplayFeedService {

    private static final Duration LOOKAHEAD = Duration.ofHours(24);

    private final FloorDisplayRepository displays;
    private final FloorDisplayPlacementRepository displayPlacements;
    private final FloorDisplayPathAttachmentRepository displayAttachments;
    private final FloorDisplayService displayService;
    private final FloorRepository floors;
    private final RoomRepository rooms;
    private final RoomPlacementRepository roomPlacements;
    private final PathWaypointRepository waypoints;
    private final ReservationRepository reservations;
    private final PathNetworkService network;
    private final FloorMapRepository maps;
    private final Clock clock;

    public FloorDisplayFeedService(FloorDisplayRepository displays, FloorDisplayPlacementRepository displayPlacements,
            FloorDisplayPathAttachmentRepository displayAttachments, FloorDisplayService displayService,
            FloorRepository floors, RoomRepository rooms, RoomPlacementRepository roomPlacements,
            PathWaypointRepository waypoints, ReservationRepository reservations, PathNetworkService network,
            FloorMapRepository maps, Clock clock) {
        this.displays = displays;
        this.displayPlacements = displayPlacements;
        this.displayAttachments = displayAttachments;
        this.displayService = displayService;
        this.floors = floors;
        this.rooms = rooms;
        this.roomPlacements = roomPlacements;
        this.waypoints = waypoints;
        this.reservations = reservations;
        this.network = network;
        this.maps = maps;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public FloorDisplayFeedResponse build(UUID displayId) {
        return build(displayId, clock.instant());
    }

    @Transactional(readOnly = true)
    public FloorDisplayFeedResponse build(UUID displayId, Instant now) {
        FloorDisplay display = displays.findById(displayId)
                .orElseThrow(() -> new NotFoundException("Display " + displayId + " nicht gefunden."));
        Floor floor = floors.findById(display.getFloorId())
                .orElseThrow(() -> new NotFoundException("Etage " + display.getFloorId() + " nicht gefunden."));
        List<Room> floorRooms = new ArrayList<>(rooms.findByFloor_IdAndStatus(floor.getId(), EntityStatus.ACTIVE));
        floorRooms.sort(Comparator.comparing(Room::getName, FloorDisplayFeedService::naturalCompare));

        FloorDisplayService.PathStatus pathStatus = displayService.pathStatus(displayId);
        Map<UUID, Result> routes = routes(displayId, pathStatus, floorRooms);

        List<RoomEntry> entries = new ArrayList<>();
        for (Room room : floorRooms) {
            List<Reservation> covering = reservations.findCovering(room.getId(), now);
            Optional<Reservation> current = covering.stream().min(Comparator.comparing(Reservation::getStartTime));
            Optional<Reservation> next = occupying(room.getId(), now, now.plus(LOOKAHEAD)).stream()
                    .filter(r -> r.getStartTime().isAfter(now)).findFirst();
            String status = covering.stream().anyMatch(r -> r.getStatus() == ReservationStatus.ACTIVE) ? "OCCUPIED"
                    : covering.isEmpty() ? "AVAILABLE" : "RESERVED";
            Result result = routes.get(room.getId());
            FloorDisplayFeedResponse.Route route = result == null || result.route() == null ? null
                    : new FloorDisplayFeedResponse.Route(result.route().direction().name(), result.route().meters(),
                            result.route().seconds());
            String reason = route != null ? null : result != null && result.reason() != null ? result.reason().name()
                    : pathStatus == FloorDisplayService.PathStatus.OK ? "ROOM_NOT_ATTACHED" : pathStatus.name();
            entries.add(new RoomEntry(room.getId(), room.getName(), status, current.map(FloorDisplayFeedService::slot)
                    .orElse(null), next.map(FloorDisplayFeedService::slot).orElse(null), route, reason));
        }
        return new FloorDisplayFeedResponse(floor.getBuilding().getName(), floor.getName(), now,
                new FloorDisplayFeedResponse.DisplayInfo(display.getName(), pathStatus.name()), entries);
    }

    /** Wayfinder results when the display is placed and attached; otherwise empty (the display status is the reason). */
    private Map<UUID, Result> routes(UUID displayId, FloorDisplayService.PathStatus status, List<Room> floorRooms) {
        if (status == FloorDisplayService.PathStatus.NOT_PLACED || status == FloorDisplayService.PathStatus.NOT_ATTACHED) {
            return Map.of();
        }
        FloorDisplayPlacement placement = displayPlacements.findById(displayId).orElse(null);
        FloorDisplayPathAttachment attachment = displayAttachments.findById(displayId).orElse(null);
        PathWaypoint waypoint = attachment == null ? null : waypoints.findById(attachment.getWaypointId()).orElse(null);
        if (placement == null || attachment == null || waypoint == null) {
            return Map.of();
        }
        Map<UUID, Marker> markers = new HashMap<>();
        floorRooms.forEach(room -> markers.put(room.getId(), null));
        roomPlacements.findByMapId(placement.getMapId()).forEach(p -> {
            if (markers.containsKey(p.getRoom().getId())) {
                markers.put(p.getRoom().getId(), new Marker(p.getX(), p.getY()));
            }
        });
        RoutingGraph graph = RoutingGraph.build(network.network(), mapInfos(), false);
        return FloorDisplayWayfinder.calculate(graph,
                new Origin(placement.getMapId(), attachment.getWaypointId(), placement.getX(), placement.getY()), markers);
    }

    /** Floor position and building per map, as {@code RoutingService} builds it for the other routing results. */
    private Map<UUID, RoutingGraph.MapInfo> mapInfos() {
        Map<UUID, RoutingGraph.MapInfo> result = new HashMap<>();
        for (var map : maps.findAllWithFloor()) {
            var floor = map.getFloor();
            result.put(map.getId(), new RoutingGraph.MapInfo(map.getId(), floor.getBuilding().getId(),
                    floor.getPosition(), floor.getName()));
        }
        return result;
    }

    /** Reservations that occupy the room (RESERVED or ACTIVE) and overlap [from, to], by start time. */
    private List<Reservation> occupying(UUID roomId, Instant from, Instant to) {
        return reservations
                .findByRoomIdAndEndTimeGreaterThanEqualAndStartTimeLessThanEqualOrderByStartTimeAsc(roomId, from, to).stream()
                .filter(r -> r.getStatus() == ReservationStatus.RESERVED || r.getStatus() == ReservationStatus.ACTIVE)
                .filter(r -> r.getEndTime().isAfter(from) && r.getStartTime().isBefore(to))
                .toList();
    }

    private static EventSlot slot(Reservation reservation) {
        return new EventSlot(reservation.getEventTitle(), reservation.getStartTime(), reservation.getEndTime());
    }

    private static final Pattern CHUNK = Pattern.compile("\\d+|\\D+");

    /** Natural order of room names: digits compare as numbers (A.2 before A.10), text ignores case. */
    static int naturalCompare(String a, String b) {
        Matcher x = CHUNK.matcher(a);
        Matcher y = CHUNK.matcher(b);
        while (x.find() && y.find()) {
            String left = x.group();
            String right = y.group();
            int cmp;
            if (Character.isDigit(left.charAt(0)) && Character.isDigit(right.charAt(0))) {
                String l = left.replaceFirst("^0+(?=.)", "");
                String r = right.replaceFirst("^0+(?=.)", "");
                cmp = l.length() != r.length() ? Integer.compare(l.length(), r.length()) : l.compareTo(r);
            } else {
                cmp = left.compareToIgnoreCase(right);
            }
            if (cmp != 0) {
                return cmp;
            }
        }
        int byLength = Integer.compare(a.length(), b.length());
        return byLength != 0 ? byLength : a.compareTo(b);
    }
}
