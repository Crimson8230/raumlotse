package at.mci.igp.raumlotse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A floor display (feature 027): a screen on one floor that shows all rooms of that floor. */
@Entity
@Table(name = "floor_display")
public class FloorDisplay {

    @Id
    private UUID id;

    @Column(name = "floor_id", nullable = false, updatable = false)
    private UUID floorId;

    @Column(nullable = false, length = 80)
    private String name;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected FloorDisplay() {
    }

    public FloorDisplay(UUID floorId, String name, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.floorId = floorId;
        this.name = name;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getFloorId() { return floorId; }
    public String getName() { return name; }
    public Instant getCreatedAt() { return createdAt; }
    public void rename(String name) { this.name = name; }
}
