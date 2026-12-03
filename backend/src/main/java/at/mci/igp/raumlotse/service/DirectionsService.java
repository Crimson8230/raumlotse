package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.BuildingEntrance;
import at.mci.igp.raumlotse.domain.Room;
import at.mci.igp.raumlotse.domain.RoomPlacement;
import at.mci.igp.raumlotse.dto.DirectionStepResponse;
import at.mci.igp.raumlotse.dto.DirectionsResponse;
import at.mci.igp.raumlotse.exception.NotFoundException;
import at.mci.igp.raumlotse.repository.BuildingEntranceRepository;
import at.mci.igp.raumlotse.repository.RoomPlacementRepository;
import at.mci.igp.raumlotse.repository.RoomRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Walking directions from the entrance of a room's building to the room (feature 028). Read-only: the route is the
 * shortest one of feature 024 (same graph, same costs, same rounding), so distance and time match {@code /api/routes}.
 */
@Service
@Transactional(readOnly = true)
public class DirectionsService {

    /** Why no directions can be given. */
    public enum Reason {
        NO_ENTRANCE, ENTRANCE_NOT_ATTACHED, ROOM_NOT_ATTACHED, SCALE_MISSING, NOT_CONNECTED, NO_ACCESSIBLE_ROUTE
    }

    private static final Logger log = LoggerFactory.getLogger(DirectionsService.class);

    private final RoomRepository rooms;
    private final RoomPlacementRepository placements;
    private final BuildingEntranceRepository entrances;
    private final PathNetworkService network;
    private final RoutingService routing;

    public DirectionsService(RoomRepository rooms, RoomPlacementRepository placements,
            BuildingEntranceRepository entrances, PathNetworkService network, RoutingService routing) {
        this.rooms = rooms;
        this.placements = placements;
        this.entrances = entrances;
        this.network = network;
        this.routing = routing;
    }

    public DirectionsResponse directions(UUID roomId, boolean accessibleOnly) {
        Room room = rooms.findById(roomId).orElseThrow(() -> new NotFoundException("Raum " + roomId + " nicht gefunden."));
        var net = network.network();
        Map<UUID, RoutingGraph.MapInfo> infos = routing.mapInfos();
        RoutingGraph graph = RoutingGraph.build(net, infos, accessibleOnly);

        UUID roomWaypoint = graph.roomWaypoint(roomId).orElse(null);
        UUID roomMap = graph.roomMap(roomId).orElse(null);
        if (roomWaypoint == null || roomMap == null) {
            return unavailable(roomId, accessibleOnly, Reason.ROOM_NOT_ATTACHED);
        }
        RoutingGraph.MapInfo roomInfo = graph.mapInfo(roomMap);
        BuildingEntrance entrance = roomInfo == null ? null
                : entrances.findByBuildingId(roomInfo.buildingId()).orElse(null);
        RoutingGraph.MapInfo entranceInfo = entrance == null ? null : infos.get(entrance.getMapId());
        if (entrance == null || entranceInfo == null || entranceInfo.floorPosition() != 0) {
            return unavailable(roomId, accessibleOnly, Reason.NO_ENTRANCE);
        }
        UUID entranceWaypoint = entrance.getWaypointId();
        if (entranceWaypoint == null || graph.node(entranceWaypoint) == null) {
            return unavailable(roomId, accessibleOnly, Reason.ENTRANCE_NOT_ATTACHED);
        }
        if (!graph.scaleAvailable(roomMap) || !graph.scaleAvailable(entrance.getMapId())) {
            return unavailable(roomId, accessibleOnly, Reason.SCALE_MISSING);
        }

        Optional<RouteCalculator.Path> path = RouteCalculator.shortest(graph, entranceWaypoint, roomWaypoint);
        if (path.isEmpty()) {
            return unavailable(roomId, accessibleOnly,
                    missingRouteReason(net, infos, accessibleOnly, entranceWaypoint, roomWaypoint));
        }

        RoomPlacement placement = placements.findById(roomId).orElse(null);
        double markerX = placement == null ? graph.node(roomWaypoint).x() : placement.getX();
        double markerY = placement == null ? graph.node(roomWaypoint).y() : placement.getY();
        List<EntranceDirectionsBuilder.Step> steps = EntranceDirectionsBuilder.build(graph, path.get(), room.getName(),
                markerX, markerY);
        return new DirectionsResponse(roomId, accessibleOnly, true, null,
                Math.round(path.get().meters() * 10.0) / 10.0, (int) Math.round(path.get().seconds()),
                steps.stream().map(DirectionsService::toResponse).toList());
    }

    private static Reason missingRouteReason(at.mci.igp.raumlotse.dto.NetworkWideResponse net,
            Map<UUID, RoutingGraph.MapInfo> infos, boolean accessibleOnly, UUID from, UUID to) {
        if (accessibleOnly && RouteCalculator.shortest(RoutingGraph.build(net, infos, false), from, to).isPresent()) {
            return Reason.NO_ACCESSIBLE_ROUTE;
        }
        boolean wouldConnect = RouteCalculator.shortest(RoutingGraph.build(net, infos, false, true), from, to)
                .isPresent();
        return wouldConnect ? Reason.SCALE_MISSING : Reason.NOT_CONNECTED;
    }

    private static DirectionsResponse unavailable(UUID roomId, boolean accessibleOnly, Reason reason) {
        log.info("directions_unavailable reason={} accessibleOnly={}", reason, accessibleOnly);
        return new DirectionsResponse(roomId, accessibleOnly, false, reason.name(), null, null, List.of());
    }

    private static DirectionStepResponse toResponse(EntranceDirectionsBuilder.Step s) {
        return new DirectionStepResponse(s.type().name(), s.floorName(), s.direction() == null ? null : s.direction().name(),
                s.meters(), s.connectionType() == null ? null : s.connectionType().name(), s.connectionName(),
                s.targetFloorName(), s.roomName(), s.doorSide() == null ? null : s.doorSide().name());
    }
}
