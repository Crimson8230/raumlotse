package at.mci.igp.raumlotse.repository;

import at.mci.igp.raumlotse.domain.EntityStatus;
import at.mci.igp.raumlotse.domain.Room;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoomRepository extends JpaRepository<Room, UUID> {

    /** Sets the short check-in code unless the room has one; returns the number of changed rows (feature 026). */
    @org.springframework.transaction.annotation.Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query(value = "update room set check_in_code = :code where id = :id and check_in_code is null", nativeQuery = true)
    int assignCheckInCode(@org.springframework.data.repository.query.Param("id") UUID id, @org.springframework.data.repository.query.Param("code") String code);

    /** Fresh value from the database, past any cached entity (feature 026). */
    @org.springframework.data.jpa.repository.Query(value = "select check_in_code from room where id = :id", nativeQuery = true)
    String findCheckInCode(@org.springframework.data.repository.query.Param("id") UUID id);

    @org.springframework.data.jpa.repository.Query(value = "select * from room where check_in_code = :code", nativeQuery = true)
    java.util.Optional<Room> findByCheckInCode(@org.springframework.data.repository.query.Param("code") String code);

    boolean existsByFloor_Building_IdAndNameIgnoreCase(UUID buildingId, String name);

    boolean existsByFloor_Building_IdAndNameIgnoreCaseAndIdNot(UUID buildingId, String name, UUID id);

    List<Room> findByStatus(EntityStatus status);

    /** Rooms of one floor in the given status (feature 027: the floor display lists the active rooms). */
    List<Room> findByFloor_IdAndStatus(UUID floorId, EntityStatus status);

    boolean existsByFloorId(UUID floorId);

    // Search candidates (feature 008): room, floor, and building all active. Two methods instead of a nullable
    // parameter avoid null-typed parameter binding issues in Hibernate.
    @Query("""
        select r from Room r
        join fetch r.floor f
        join fetch f.building b
        where r.status = at.mci.igp.raumlotse.domain.EntityStatus.ACTIVE
          and f.status = at.mci.igp.raumlotse.domain.EntityStatus.ACTIVE
          and b.status = at.mci.igp.raumlotse.domain.EntityStatus.ACTIVE
    """)
    List<Room> findSearchCandidates();

    @Query("""
        select r from Room r
        join fetch r.floor f
        join fetch f.building b
        where r.status = at.mci.igp.raumlotse.domain.EntityStatus.ACTIVE
          and f.status = at.mci.igp.raumlotse.domain.EntityStatus.ACTIVE
          and b.status = at.mci.igp.raumlotse.domain.EntityStatus.ACTIVE
          and b.id = :buildingId
    """)
    List<Room> findSearchCandidatesInBuilding(@Param("buildingId") UUID buildingId);

    // Map placement (feature 012): active rooms of a floor that have no position on a map yet.
    @Query("""
        select r from Room r
        where r.floor.id = :floorId
          and r.status = at.mci.igp.raumlotse.domain.EntityStatus.ACTIVE
          and not exists (select 1 from RoomPlacement p where p.room.id = r.id)
        order by r.name
    """)
    List<Room> findUnplacedActiveByFloorId(@Param("floorId") UUID floorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") UUID id);
}
