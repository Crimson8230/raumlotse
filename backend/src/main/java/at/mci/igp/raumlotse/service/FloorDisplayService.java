package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.Floor;
import at.mci.igp.raumlotse.domain.FloorDisplay;
import at.mci.igp.raumlotse.domain.FloorDisplayPathAttachment;
import at.mci.igp.raumlotse.domain.FloorDisplayPlacement;
import at.mci.igp.raumlotse.domain.FloorMap;
import at.mci.igp.raumlotse.domain.PathWaypoint;
import at.mci.igp.raumlotse.dto.FloorDisplayResponse;
import at.mci.igp.raumlotse.dto.FloorDisplayTokenResponse;
import at.mci.igp.raumlotse.dto.MapFloorDisplaysResponse;
import at.mci.igp.raumlotse.exception.ConflictException;
import at.mci.igp.raumlotse.exception.MapRequestException;
import at.mci.igp.raumlotse.exception.NotFoundException;
import at.mci.igp.raumlotse.repository.FloorDisplayPathAttachmentRepository;
import at.mci.igp.raumlotse.repository.FloorDisplayPlacementRepository;
import at.mci.igp.raumlotse.repository.FloorDisplayRepository;
import at.mci.igp.raumlotse.repository.FloorMapRepository;
import at.mci.igp.raumlotse.repository.FloorRepository;
import at.mci.igp.raumlotse.repository.MapReferenceSegmentRepository;
import at.mci.igp.raumlotse.repository.PathWaypointRepository;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Floor displays (feature 027): creation, naming, placement on the floor's map and attachment to the path network.
 * Writes only touch the display's own tables; maps, room placements and the path network are only read.
 */
@Service
@Transactional
public class FloorDisplayService {

    /** Why a display can or cannot show walking directions. */
    public enum PathStatus { OK, NOT_PLACED, NOT_ATTACHED, NO_ORIENTATION, SCALE_MISSING }

    public record PlaceResult(boolean created) {
    }

    public record AttachResult(boolean created) {
    }

    private static final Logger log = LoggerFactory.getLogger(FloorDisplayService.class);
    private static final int MAX_NAME = 80;

    private final FloorDisplayRepository displays;
    private final FloorDisplayPlacementRepository placements;
    private final FloorDisplayPathAttachmentRepository attachments;
    private final FloorDisplayTokenService tokens;
    private final FloorRepository floors;
    private final FloorMapRepository maps;
    private final PathWaypointRepository waypoints;
    private final MapReferenceSegmentRepository references;
    private final Clock clock;

    public FloorDisplayService(FloorDisplayRepository displays, FloorDisplayPlacementRepository placements,
            FloorDisplayPathAttachmentRepository attachments, FloorDisplayTokenService tokens, FloorRepository floors,
            FloorMapRepository maps, PathWaypointRepository waypoints, MapReferenceSegmentRepository references,
            Clock clock) {
        this.displays = displays;
        this.placements = placements;
        this.attachments = attachments;
        this.tokens = tokens;
        this.floors = floors;
        this.maps = maps;
        this.waypoints = waypoints;
        this.references = references;
        this.clock = clock;
    }

    // ---- administration

    @Transactional(readOnly = true)
    public List<FloorDisplayResponse> list(UUID floorId) {
        Floor floor = requireFloor(floorId);
        return displays.findByFloorId(floorId).stream().sorted(Comparator.comparing(FloorDisplay::getName,
                String.CASE_INSENSITIVE_ORDER)).map(d -> toResponse(d, floor)).toList();
    }

    public FloorDisplayResponse create(UUID floorId, String rawName) {
        Floor floor = requireFloor(floorId);
        String name = validName(rawName);
        if (displays.existsByFloorIdAndNameIgnoreCase(floorId, name)) {
            throw new ConflictException("Auf dieser Etage gibt es schon ein Display mit diesem Namen.",
                    "FLOOR_DISPLAY_NAME_TAKEN");
        }
        FloorDisplay saved = displays.saveAndFlush(new FloorDisplay(floorId, name, clock.instant()));
        log.info("floor_display_created floorDisplayId={}", saved.getId());
        return toResponse(saved, floor);
    }

    public FloorDisplayResponse rename(UUID displayId, String rawName) {
        FloorDisplay display = requireDisplay(displayId);
        String name = validName(rawName);
        if (displays.existsByFloorIdAndNameIgnoreCaseAndIdNot(display.getFloorId(), name, displayId)) {
            throw new ConflictException("Auf dieser Etage gibt es schon ein Display mit diesem Namen.",
                    "FLOOR_DISPLAY_NAME_TAKEN");
        }
        display.rename(name);
        displays.saveAndFlush(display);
        return toResponse(display, requireFloor(display.getFloorId()));
    }

    public void delete(UUID displayId) {
        FloorDisplay display = requireDisplay(displayId);
        displays.delete(display);
        displays.flush();
        log.info("floor_display_deleted floorDisplayId={}", displayId);
    }

    @Transactional(readOnly = true)
    public FloorDisplayTokenResponse tokenStatus(UUID displayId) {
        requireDisplay(displayId);
        return tokens.status(displayId).map(t -> new FloorDisplayTokenResponse(true, t.getCreatedAt(),
                t.getLastUsedAt(), null)).orElseGet(FloorDisplayTokenResponse::inactive);
    }

    public FloorDisplayTokenResponse createOrRotateToken(UUID displayId, UUID adminId) {
        requireDisplay(displayId);
        var created = tokens.createOrRotate(displayId, adminId);
        log.info("floor_display_token_created floorDisplayId={}", displayId);
        return new FloorDisplayTokenResponse(true, created.token().getCreatedAt(), null, created.secret());
    }

    public void revokeToken(UUID displayId) {
        requireDisplay(displayId);
        tokens.revoke(displayId);
        log.info("floor_display_token_revoked floorDisplayId={}", displayId);
    }

    // ---- map placement and attachment

    @Transactional(readOnly = true)
    public MapFloorDisplaysResponse onMap(UUID mapId) {
        FloorMap map = requireMap(mapId);
        List<FloorDisplay> onFloor = displays.findByFloorId(map.getFloor().getId());
        var placed = new java.util.ArrayList<MapFloorDisplaysResponse.Placed>();
        var unplaced = new java.util.ArrayList<MapFloorDisplaysResponse.Unplaced>();
        for (FloorDisplay display : onFloor.stream()
                .sorted(Comparator.comparing(FloorDisplay::getName, String.CASE_INSENSITIVE_ORDER)).toList()) {
            Optional<FloorDisplayPlacement> placement = placements.findById(display.getId())
                    .filter(p -> p.getMapId().equals(mapId));
            if (placement.isEmpty()) {
                unplaced.add(new MapFloorDisplaysResponse.Unplaced(display.getId(), display.getName()));
                continue;
            }
            Optional<FloorDisplayPathAttachment> attachment = attachments.findById(display.getId());
            placed.add(new MapFloorDisplaysResponse.Placed(display.getId(), display.getName(),
                    placement.get().getX(), placement.get().getY(),
                    attachment.map(FloorDisplayPathAttachment::getWaypointId).orElse(null),
                    pathStatus(placement, attachment, map).name()));
        }
        return new MapFloorDisplaysResponse(placed, unplaced);
    }

    public PlaceResult place(UUID mapId, UUID displayId, Double x, Double y) {
        requireFraction(x, "x");
        requireFraction(y, "y");
        FloorMap map = requireMap(mapId);
        FloorDisplay display = requireDisplay(displayId);
        if (!display.getFloorId().equals(map.getFloor().getId())) {
            log.warn("floor_display_placement_rejected code=DISPLAY_FLOOR_MISMATCH mapId={}", mapId);
            throw new ConflictException("Das Display gehört nicht zur Etage dieser Karte.", "DISPLAY_FLOOR_MISMATCH");
        }
        boolean existed = placements.existsById(displayId);
        placements.upsert(displayId, mapId, x, y);
        return new PlaceResult(!existed);
    }

    public void removePlacement(UUID mapId, UUID displayId) {
        var placement = placements.findById(displayId).filter(p -> p.getMapId().equals(mapId))
                .orElseThrow(() -> new NotFoundException("Display " + displayId + " ist nicht auf Karte " + mapId + "."));
        placements.delete(placement);
        placements.flush();
    }

    public AttachResult attach(UUID mapId, UUID displayId, UUID waypointId) {
        requireMap(mapId);
        requireDisplay(displayId);
        placements.findById(displayId).filter(p -> p.getMapId().equals(mapId)).orElseThrow(() -> new ConflictException(
                "Das Display ist auf dieser Karte nicht platziert.", "DISPLAY_NOT_PLACED"));
        PathWaypoint waypoint = waypoints.findById(waypointId)
                .orElseThrow(() -> new NotFoundException("Wegpunkt " + waypointId + " nicht gefunden."));
        if (!waypoint.getMapId().equals(mapId)) {
            throw new ConflictException("Der Wegpunkt gehört zu einer anderen Karte.", "WAYPOINT_MAP_MISMATCH");
        }
        boolean existed = attachments.existsById(displayId);
        attachments.upsert(displayId, mapId, waypointId);
        return new AttachResult(!existed);
    }

    public void removeAttachment(UUID mapId, UUID displayId) {
        var attachment = attachments.findById(displayId).filter(a -> a.getMapId().equals(mapId))
                .orElseThrow(() -> new NotFoundException("Display " + displayId + " ist nicht an Karte " + mapId
                        + " angebunden."));
        attachments.delete(attachment);
        attachments.flush();
    }

    // ---- status

    /** Path status of a display for administrators and the feed. */
    @Transactional(readOnly = true)
    public PathStatus pathStatus(UUID displayId) {
        Optional<FloorDisplayPlacement> placement = placements.findById(displayId);
        if (placement.isEmpty()) {
            return PathStatus.NOT_PLACED;
        }
        FloorMap map = maps.findById(placement.get().getMapId()).orElse(null);
        return map == null ? PathStatus.NOT_PLACED : pathStatus(placement, attachments.findById(displayId), map);
    }

    private PathStatus pathStatus(Optional<FloorDisplayPlacement> placement, Optional<FloorDisplayPathAttachment> attachment,
            FloorMap map) {
        if (placement.isEmpty()) {
            return PathStatus.NOT_PLACED;
        }
        if (attachment.isEmpty()) {
            return PathStatus.NOT_ATTACHED;
        }
        if (!references.existsById(map.getId())) {
            return PathStatus.SCALE_MISSING;
        }
        PathWaypoint waypoint = waypoints.findById(attachment.get().getWaypointId()).orElse(null);
        if (waypoint == null) {
            return PathStatus.NOT_ATTACHED;
        }
        double dx = (placement.get().getX() - waypoint.getX()) * map.getWidthPx();
        double dy = (placement.get().getY() - waypoint.getY()) * map.getHeightPx();
        if (Math.hypot(dx, dy) < PathGeometry.COINCIDENCE_EPSILON * Math.min(map.getWidthPx(), map.getHeightPx())) {
            return PathStatus.NO_ORIENTATION;
        }
        return PathStatus.OK;
    }

    // ---- helpers

    private FloorDisplayResponse toResponse(FloorDisplay display, Floor floor) {
        Optional<FloorDisplayPlacement> placement = placements.findById(display.getId());
        PathStatus status = placement.isEmpty() ? PathStatus.NOT_PLACED
                : maps.findById(placement.get().getMapId()).map(m -> pathStatus(placement,
                        attachments.findById(display.getId()), m)).orElse(PathStatus.NOT_PLACED);
        FloorDisplayTokenResponse token = tokens.status(display.getId())
                .map(t -> new FloorDisplayTokenResponse(true, t.getCreatedAt(), t.getLastUsedAt(), null))
                .orElseGet(FloorDisplayTokenResponse::inactive);
        return new FloorDisplayResponse(display.getId(), floor.getId(), floor.getBuilding().getName(), floor.getName(),
                display.getName(), placement.map(FloorDisplayPlacement::getMapId).orElse(null), status.name(), token);
    }

    private Floor requireFloor(UUID floorId) {
        return floors.findById(floorId).orElseThrow(() -> new NotFoundException("Etage " + floorId + " nicht gefunden."));
    }

    private FloorDisplay requireDisplay(UUID displayId) {
        return displays.findById(displayId)
                .orElseThrow(() -> new NotFoundException("Display " + displayId + " nicht gefunden."));
    }

    private FloorMap requireMap(UUID mapId) {
        return maps.findByIdWithFloor(mapId).orElseThrow(() -> new NotFoundException("Karte " + mapId + " nicht gefunden."));
    }

    private static String validName(String raw) {
        String name = raw == null ? "" : raw.strip();
        if (name.isEmpty() || name.length() > MAX_NAME) {
            throw new MapRequestException(HttpStatus.UNPROCESSABLE_CONTENT, "FLOOR_DISPLAY_NAME_INVALID",
                    "Der Name muss 1 bis " + MAX_NAME + " Zeichen lang sein.");
        }
        return name;
    }

    private static void requireFraction(Double value, String name) {
        if (value == null || Double.isNaN(value) || value < 0.0 || value > 1.0) {
            throw new MapRequestException(HttpStatus.UNPROCESSABLE_CONTENT, "POSITION_OUT_OF_RANGE",
                    "Position " + name + " muss zwischen 0 und 1 liegen.");
        }
    }
}
