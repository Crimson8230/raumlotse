package at.mci.igp.raumlotse.repository;

import at.mci.igp.raumlotse.domain.FloorDisplayPathAttachment;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FloorDisplayPathAttachmentRepository extends JpaRepository<FloorDisplayPathAttachment, UUID> {

    List<FloorDisplayPathAttachment> findByMapId(UUID mapId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
        insert into floor_display_path_attachment (floor_display_id, map_id, waypoint_id) values (:displayId, :mapId, :waypointId)
        on conflict (floor_display_id) do update set map_id = excluded.map_id, waypoint_id = excluded.waypoint_id
    """, nativeQuery = true)
    void upsert(@Param("displayId") UUID displayId, @Param("mapId") UUID mapId, @Param("waypointId") UUID waypointId);
}
