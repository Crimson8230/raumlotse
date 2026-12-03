package at.mci.igp.raumlotse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Position of one floor display on a map, as fractions (0..1) of the image width and height (feature 027). */
@Entity
@Table(name = "floor_display_placement")
public class FloorDisplayPlacement {

    @Id
    @Column(name = "floor_display_id")
    private UUID floorDisplayId;

    @Column(name = "map_id", nullable = false)
    private UUID mapId;

    @Column(nullable = false)
    private double x;

    @Column(nullable = false)
    private double y;

    protected FloorDisplayPlacement() {
    }

    public UUID getFloorDisplayId() { return floorDisplayId; }
    public UUID getMapId() { return mapId; }
    public double getX() { return x; }
    public double getY() { return y; }
}
