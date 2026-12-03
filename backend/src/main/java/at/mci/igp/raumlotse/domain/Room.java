package at.mci.igp.raumlotse.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

@Entity
@Table(name = "room")
public class Room {

    @Id
    @GeneratedValue
    @UuidGenerator
    private UUID id;

    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "floor_id", nullable = false)
    private Floor floor;

    @Enumerated(EnumType.STRING)
    private EntityStatus status = EntityStatus.ACTIVE;

    @Column(name = "not_barrier_free", nullable = false)
    private boolean notBarrierFree;

    /** Short code of the check-in link in the door sign QR code (feature 026); set only through the repository. */
    @Column(name = "check_in_code", insertable = false, updatable = false)
    private String checkInCode;

    @Version
    private Long version;

    @CreationTimestamp
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    @OneToMany(mappedBy = "room", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SeatingArrangement> seatingArrangements = new ArrayList<>();

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "room_equipment",
            joinColumns = @JoinColumn(name = "room_id"),
            inverseJoinColumns = @JoinColumn(name = "equipment_type_id"))
    private List<EquipmentType> equipmentTypes = new ArrayList<>();

    protected Room() {
    }

    public Room(String name, Floor floor) {
        this.name = name;
        this.floor = floor;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Floor getFloor() {
        return floor;
    }

    public void setFloor(Floor floor) {
        this.floor = floor;
    }

    public EntityStatus getStatus() {
        return status;
    }

    public void setStatus(EntityStatus status) {
        this.status = status;
    }

    public boolean isNotBarrierFree() {
        return notBarrierFree;
    }

    public void setNotBarrierFree(boolean notBarrierFree) {
        this.notBarrierFree = notBarrierFree;
    }

    /** Step-free reachable: ground floor or elevator in the building, unless explicitly excluded (FR-009). */
    public boolean isBarrierFreeReachable() {
        return (floor.isGroundFloor() || floor.getBuilding().hasElevator()) && !notBarrierFree;
    }

    public String getCheckInCode() {
        return checkInCode;
    }

    public Long getVersion() {
        return version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<SeatingArrangement> getSeatingArrangements() {
        return seatingArrangements;
    }

    public List<EquipmentType> getEquipmentTypes() {
        return equipmentTypes;
    }

    public void setEquipmentTypes(List<EquipmentType> equipmentTypes) {
        this.equipmentTypes.clear();
        if (equipmentTypes != null) {
            this.equipmentTypes.addAll(equipmentTypes);
        }
    }

    public void replaceSeatingArrangements(List<SeatingArrangement> replacement) {
        seatingArrangements.removeIf(existing ->
                replacement.stream().noneMatch(r -> r.getName().equalsIgnoreCase(existing.getName())));

        for (SeatingArrangement rep : replacement) {
            var existingOpt = seatingArrangements.stream()
                    .filter(e -> e.getName().equalsIgnoreCase(rep.getName()))
                    .findFirst();
            if (existingOpt.isPresent()) {
                existingOpt.get().setMaxCapacity(rep.getMaxCapacity());
            } else {
                rep.setRoom(this);
                seatingArrangements.add(rep);
            }
        }
    }
}
