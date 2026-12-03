package at.mci.igp.raumlotse;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;

/**
 * Fixtures for the floor display (feature 027): a floor with a scaled map, a corridor of waypoints, attached rooms
 * and helpers to create displays, tokens, placements and attachments through the API. {@link #snapshotMapTables()}
 * captures all pre-existing map data so tests can prove that display operations leave it untouched.
 */
abstract class FloorDisplayIntegrationSupport extends RoutingIntegrationSupport {

    /** Existing (feature 012/023) tables whose content must never change because of displays. */
    static final List<String> MAP_TABLES = List.of("floor_map", "room_placement", "connection", "connection_point",
            "path_waypoint", "path_segment", "map_reference_segment", "room_path_attachment",
            "connection_point_path_attachment");

    @BeforeEach
    void floorDisplayCleanup() {
        for (String table : List.of("floor_display_path_attachment", "floor_display_placement",
                "floor_display_token", "floor_display")) {
            db.update("delete from " + table);
        }
    }

    /** Row count and a content fingerprint per existing map table (stable under row order). */
    protected Map<String, String> snapshotMapTables() {
        Map<String, String> result = new LinkedHashMap<>();
        for (String table : MAP_TABLES) {
            // floor_map has bookkeeping timestamps that only move when the map itself is edited; they are part of
            // the fingerprint on purpose: a display must not touch them either.
            Long count = db.queryForObject("select count(*) from " + table, Long.class);
            String hash = db.queryForObject("select coalesce(md5(string_agg(t::text, '|' order by t::text)), '') from "
                    + table + " t", String.class);
            result.put(table, count + ":" + hash);
        }
        return result;
    }

    protected UUID display(UUID floor, String name) throws Exception {
        String body = mvc.perform(post("/api/admin/floors/" + floor + "/displays")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"" + name + "\"}")
                        .with(actor(admin)).with(csrf()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    /** Creates or rotates the display's token and returns the one-time secret. */
    protected String token(UUID display) throws Exception {
        String body = mvc.perform(put("/api/admin/floor-displays/" + display + "/token")
                        .with(actor(admin)).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.secret");
    }

    protected void placeDisplay(UUID map, UUID display, double x, double y) throws Exception {
        send(put("/api/maps/" + map + "/floor-displays/" + display + "/placement"),
                "{\"x\":" + x + ",\"y\":" + y + "}");
    }

    protected void attachDisplay(UUID map, UUID display, UUID waypoint) throws Exception {
        send(put("/api/maps/" + map + "/floor-displays/" + display + "/path-attachment"),
                "{\"waypointId\":\"" + waypoint + "\"}");
    }

    /** Places the display just north of the waypoint (marker 0.2 above), like {@link #roomAt}, and attaches it. */
    protected void displayAt(UUID map, UUID display, UUID waypoint, double x, double y) throws Exception {
        placeDisplay(map, display, x, y - 0.2);
        attachDisplay(map, display, waypoint);
    }
}
