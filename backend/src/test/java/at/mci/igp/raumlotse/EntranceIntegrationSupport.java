package at.mci.igp.raumlotse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;

/**
 * Fixtures for the building entrance and the directions (feature 028). Builds on the routing fixtures (two floors,
 * scaled 200 x 100 px maps: 1 relative x unit = 20 m, 1 relative y unit = 10 m).
 * {@link #snapshotMapTables()} captures all pre-existing map data so tests can prove that entrance operations leave
 * it untouched.
 */
abstract class EntranceIntegrationSupport extends RoutingIntegrationSupport {

    /** Existing (features 012/023/027) tables whose content must never change because of an entrance. */
    static final List<String> MAP_TABLES = List.of("floor_map", "room_placement", "connection", "connection_point",
            "path_waypoint", "path_segment", "map_reference_segment", "room_path_attachment",
            "connection_point_path_attachment", "floor_display_placement", "floor_display_path_attachment");

    @BeforeEach
    void entranceCleanup() {
        db.update("delete from building_entrance");
    }

    /** Row count and a content fingerprint per existing map table (stable under row order). */
    protected Map<String, String> snapshotMapTables() {
        Map<String, String> result = new LinkedHashMap<>();
        for (String table : MAP_TABLES) {
            Long count = db.queryForObject("select count(*) from " + table, Long.class);
            String hash = db.queryForObject("select coalesce(md5(string_agg(t::text, '|' order by t::text)), '') from "
                    + table + " t", String.class);
            result.put(table, count + ":" + hash);
        }
        return result;
    }

    protected void setEntrance(UUID map, double x, double y) throws Exception {
        send(put("/api/maps/" + map + "/entrance"), "{\"x\":" + x + ",\"y\":" + y + "}");
    }

    protected void attachEntrance(UUID map, UUID waypoint) throws Exception {
        send(put("/api/maps/" + map + "/entrance/path-attachment"), "{\"waypointId\":\"" + waypoint + "\"}");
    }

    /** Places the entrance just west of the waypoint and attaches it there. */
    protected void entranceAt(UUID map, UUID waypoint, double x, double y) throws Exception {
        setEntrance(map, Math.max(0.0, x - 0.05), y);
        attachEntrance(map, waypoint);
    }
}
