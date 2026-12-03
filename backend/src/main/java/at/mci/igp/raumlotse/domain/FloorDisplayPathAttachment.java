package at.mci.igp.raumlotse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Links a placed floor display to the waypoint where its viewer stands; at most one per display (feature 027). */
@Entity
@Table(name = "floor_display_path_attachment")
public class FloorDisplayPathAttachment {

    @Id
    @Column(name = "floor_display_id")
    private UUID floorDisplayId;

    @Column(name = "map_id", nullable = false)
    private UUID mapId;

    @Column(name = "waypoint_id", nullable = false)
    private UUID waypointId;

    protected FloorDisplayPathAttachment() {
    }

    public UUID getFloorDisplayId() { return floorDisplayId; }
    public UUID getMapId() { return mapId; }
    public UUID getWaypointId() { return waypointId; }
}
