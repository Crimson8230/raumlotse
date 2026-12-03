package at.mci.igp.raumlotse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * The entrance of a building: a point on the ground-floor map, optionally attached to a waypoint of the path network.
 * At most one per building (feature 028). Position values are fractions (0..1) of the map image.
 */
@Entity
@Table(name = "building_entrance")
public class BuildingEntrance {

    @Id
    private UUID id;

    @Column(name = "building_id", nullable = false, updatable = false)
    private UUID buildingId;

    @Column(name = "map_id", nullable = false)
    private UUID mapId;

    @Column(nullable = false)
    private double x;

    @Column(nullable = false)
    private double y;

    @Column(name = "waypoint_id")
    private UUID waypointId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected BuildingEntrance() {
    }

    public BuildingEntrance(UUID buildingId, UUID mapId, double x, double y) {
        this.id = UUID.randomUUID();
        this.buildingId = buildingId;
        this.mapId = mapId;
        this.x = x;
        this.y = y;
        this.createdAt = Instant.now();
    }

    public void moveTo(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public void attachTo(UUID waypointId) {
        this.waypointId = waypointId;
    }

    public void detach() {
        this.waypointId = null;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBuildingId() {
        return buildingId;
    }

    public UUID getMapId() {
        return mapId;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public UUID getWaypointId() {
        return waypointId;
    }
}
