package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.BuildingEntrance;
import at.mci.igp.raumlotse.domain.FloorMap;
import at.mci.igp.raumlotse.domain.PathWaypoint;
import at.mci.igp.raumlotse.dto.EntranceResponse;
import at.mci.igp.raumlotse.exception.ConflictException;
import at.mci.igp.raumlotse.exception.MapRequestException;
import at.mci.igp.raumlotse.exception.NotFoundException;
import at.mci.igp.raumlotse.repository.BuildingEntranceRepository;
import at.mci.igp.raumlotse.repository.FloorMapRepository;
import at.mci.igp.raumlotse.repository.PathWaypointRepository;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The entrance of a building (feature 028): at most one per building, only on the map of the ground floor, optionally
 * attached to a waypoint of the path network. Writes only touch the entrance table; maps and the network are read.
 */
@Service
@Transactional
public class BuildingEntranceService {

    public record Saved(EntranceResponse entrance, boolean created) {
    }

    private static final Logger log = LoggerFactory.getLogger(BuildingEntranceService.class);

    private final BuildingEntranceRepository entrances;
    private final FloorMapRepository maps;
    private final PathWaypointRepository waypoints;

    public BuildingEntranceService(BuildingEntranceRepository entrances, FloorMapRepository maps,
            PathWaypointRepository waypoints) {
        this.entrances = entrances;
        this.maps = maps;
        this.waypoints = waypoints;
    }

    /** The entrance if it lies on this map; empty when the building has none or it is on another map. */
    @Transactional(readOnly = true)
    public Optional<EntranceResponse> onMap(UUID mapId) {
        requireMap(mapId);
        return entrances.findByMapId(mapId).map(BuildingEntranceService::toResponse);
    }

    /** Sets the entrance or moves it; an existing attachment stays when the entrance is moved on the same map. */
    public Saved set(UUID mapId, Double x, Double y) {
        requireFraction(x, "x");
        requireFraction(y, "y");
        FloorMap map = requireMap(mapId);
        if (map.getFloor().getPosition() != 0) {
            log.warn("entrance_rejected code=ENTRANCE_NOT_GROUND_FLOOR mapId={}", mapId);
            throw new ConflictException("Der Eingang kann nur im Erdgeschoss gesetzt werden.",
                    "ENTRANCE_NOT_GROUND_FLOOR");
        }
        UUID buildingId = map.getFloor().getBuilding().getId();
        Optional<BuildingEntrance> existing = entrances.findByBuildingId(buildingId);
        if (existing.isPresent()) {
            BuildingEntrance entrance = existing.get();
            if (!entrance.getMapId().equals(mapId)) {
                log.warn("entrance_rejected code=ENTRANCE_EXISTS mapId={}", mapId);
                throw new ConflictException("Das Gebäude hat bereits einen Eingang auf einer anderen Karte.",
                        "ENTRANCE_EXISTS");
            }
            entrance.moveTo(x, y);
            return new Saved(toResponse(entrances.save(entrance)), false);
        }
        BuildingEntrance created = entrances.save(new BuildingEntrance(buildingId, mapId, x, y));
        log.info("entrance_set mapId={}", mapId);
        return new Saved(toResponse(created), true);
    }

    public void remove(UUID mapId) {
        requireMap(mapId);
        BuildingEntrance entrance = requireEntrance(mapId);
        entrances.delete(entrance);
        entrances.flush();
        log.info("entrance_removed mapId={}", mapId);
    }

    public EntranceResponse attach(UUID mapId, UUID waypointId) {
        requireMap(mapId);
        BuildingEntrance entrance = requireEntrance(mapId);
        PathWaypoint waypoint = waypoints.findById(waypointId)
                .orElseThrow(() -> new NotFoundException("Wegpunkt " + waypointId + " nicht gefunden."));
        if (!waypoint.getMapId().equals(mapId)) {
            throw new ConflictException("Der Wegpunkt gehört zu einer anderen Karte.", "WAYPOINT_MAP_MISMATCH");
        }
        entrance.attachTo(waypointId);
        return toResponse(entrances.save(entrance));
    }

    public void detach(UUID mapId) {
        requireMap(mapId);
        BuildingEntrance entrance = requireEntrance(mapId);
        if (entrance.getWaypointId() == null) {
            throw new NotFoundException("Der Eingang ist nicht angebunden.");
        }
        entrance.detach();
        entrances.save(entrance);
    }

    private BuildingEntrance requireEntrance(UUID mapId) {
        return entrances.findByMapId(mapId)
                .orElseThrow(() -> new NotFoundException("Auf Karte " + mapId + " gibt es keinen Eingang."));
    }

    private FloorMap requireMap(UUID mapId) {
        return maps.findByIdWithFloor(mapId)
                .orElseThrow(() -> new NotFoundException("Karte " + mapId + " nicht gefunden."));
    }

    static EntranceResponse toResponse(BuildingEntrance e) {
        return new EntranceResponse(e.getId(), e.getBuildingId(), e.getMapId(), e.getX(), e.getY(), e.getWaypointId(),
                e.getWaypointId() != null);
    }

    private static void requireFraction(Double value, String name) {
        if (value == null || Double.isNaN(value) || value < 0.0 || value > 1.0) {
            throw new MapRequestException(HttpStatus.UNPROCESSABLE_CONTENT, "POSITION_OUT_OF_RANGE",
                    "Position " + name + " muss zwischen 0 und 1 liegen.");
        }
    }
}
