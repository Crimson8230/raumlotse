package at.mci.igp.raumlotse.repository;

import at.mci.igp.raumlotse.domain.FloorDisplayPlacement;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FloorDisplayPlacementRepository extends JpaRepository<FloorDisplayPlacement, UUID> {

    List<FloorDisplayPlacement> findByMapId(UUID mapId);

    /** Insert-or-move in one statement (last write wins). The attachment, if any, stays with its display. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
        insert into floor_display_placement (floor_display_id, map_id, x, y) values (:displayId, :mapId, :x, :y)
        on conflict (floor_display_id) do update set map_id = excluded.map_id, x = excluded.x, y = excluded.y
    """, nativeQuery = true)
    void upsert(@Param("displayId") UUID displayId, @Param("mapId") UUID mapId, @Param("x") double x,
            @Param("y") double y);
}
