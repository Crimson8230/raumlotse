package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Feature 027, FR-041/042/043 and SC-011: the data that already exists on maps (placements, connections, waypoints,
 * segments, scale, attachments) is never changed or removed by anything done with displays; deleting map data only
 * ever removes the display's own placement and attachment.
 */
class FloorDisplayMapIsolationIntegrationTest extends FloorDisplayIntegrationSupport {

    private UUID wp1;
    private UUID wp2;
    private UUID roomA;
    private UUID roomB;

    private void drawMap() throws Exception {
        wp1 = waypoint(mapEg, 0.2, 0.5);
        wp2 = waypoint(mapEg, 0.8, 0.5);
        segment(mapEg, wp1, wp2);
        roomA = room("A.101", floorEg);
        roomB = room("A.102", floorEg);
        roomAt(mapEg, roomA, wp1, 0.2, 0.5);
        roomAt(mapEg, roomB, wp2, 0.8, 0.5);
        UUID stairs = connection("Treppe 1", "STAIRS");
        UUID point = connectionPoint(stairs, mapEg, 0.5, 0.5);
        UUID wpMid = waypoint(mapEg, 0.5, 0.5);
        segment(mapEg, wp1, wpMid);
        attachPoint(mapEg, point, wpMid);
    }

    @Test
    void everyDisplayOperationLeavesTheExistingMapDataIdentical() throws Exception {
        drawMap();
        var before = snapshotMapTables();

        UUID d1 = display(floorEg, "Aufzugsflur");
        UUID d2 = display(floorEg, "Haupteingang");
        token(d1);
        displayAt(mapEg, d1, wp1, 0.2, 0.5);
        displayAt(mapEg, d2, wp2, 0.8, 0.5);
        placeDisplay(mapEg, d1, 0.3, 0.3);
        attachDisplay(mapEg, d1, wp2);
        mvc.perform(delete("/api/maps/" + mapEg + "/floor-displays/" + d1 + "/path-attachment").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/maps/" + mapEg + "/floor-displays/" + d1 + "/placement").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/floor-displays/" + d2).with(actor(admin)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/floor-displays/" + d1).with(actor(admin)).with(csrf())).andExpect(status().isNoContent());

        assertThat(snapshotMapTables()).isEqualTo(before);
    }

    @Test
    void deletingMapDataOnlyReleasesTheDisplaysOwnRows() throws Exception {
        drawMap();
        UUID d = display(floorEg, "A");
        String secret = token(d);
        displayAt(mapEg, d, wp1, 0.2, 0.5);
        assertThat(count("floor_display_placement")).isEqualTo(1);

        // deleting the waypoint releases only the attachment (the room attached to it is released by feature 023)
        mvc.perform(delete("/api/maps/" + mapEg + "/waypoints/" + wp1).with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(count("floor_display_path_attachment")).isZero();
        assertThat(count("floor_display_placement")).isEqualTo(1);

        // deleting the room placement leaves the display alone
        mvc.perform(delete("/api/maps/" + mapEg + "/placements/" + roomA).with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(count("floor_display_placement")).isEqualTo(1);

        // deleting the map removes only the display's placement; display and token stay
        mvc.perform(delete("/api/maps/" + mapEg).with(actor(admin)).with(csrf())).andExpect(status().isNoContent());
        assertThat(count("floor_display_placement")).isZero();
        assertThat(count("floor_display")).isEqualTo(1);
        assertThat(count("floor_display_token")).isEqualTo(1);
        assertThat(secret).isNotBlank();
    }

    @Test
    void splittingASegmentAndAttachingOnTheNewWaypointKeepsTheNetworkAndItsLength() throws Exception {
        drawMap();
        UUID segmentId = db.queryForObject("select id from path_segment where map_id = ? and a_id in (?,?) and b_id in (?,?)",
                UUID.class, mapEg, wp1, wp2, wp1, wp2);
        double lengthBefore = totalLengthMeters();
        UUID d = display(floorEg, "A");
        String body = mvc.perform(post("/api/maps/" + mapEg + "/segments/" + segmentId + "/split")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"x\":0.6,\"y\":0.5}")
                        .with(actor(admin)).with(csrf()))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
        UUID newWaypoint = UUID.fromString(JsonPath.read(body, "$.waypoint.id"));
        displayAt(mapEg, d, newWaypoint, 0.6, 0.5);

        assertThat(totalLengthMeters()).isEqualTo(lengthBefore, org.assertj.core.data.Offset.offset(0.05));
        assertThat(count("path_waypoint where map_id = '" + mapEg + "' and id = '" + newWaypoint + "'")).isEqualTo(1);
    }

    @Test
    void savingRoomPlacementsAndDisplayPlacementsDoNotOverwriteEachOther() throws Exception {
        drawMap();
        UUID d = display(floorEg, "A");
        displayAt(mapEg, d, wp1, 0.2, 0.5);
        var roomsBefore = db.queryForList("select room_id, x, y from room_placement order by room_id::text");
        placeDisplay(mapEg, d, 0.9, 0.9);
        assertThat(db.queryForList("select room_id, x, y from room_placement order by room_id::text")).isEqualTo(roomsBefore);
        place(mapEg, roomA, 0.3, 0.3);
        assertThat(db.queryForObject("select x from floor_display_placement where floor_display_id = ?", Double.class, d))
                .isEqualTo(0.9);
    }

    private long count(String tableAndWhere) {
        return db.queryForObject("select count(*) from " + tableAndWhere, Long.class);
    }

    private double totalLengthMeters() {
        // 200x100 px map, reference 20 m across the full width => 1 relative x = 20 m, 1 relative y = 10 m
        return db.query("select a.x ax, a.y ay, b.x bx, b.y by from path_segment s join path_waypoint a on a.id = s.a_id "
                + "join path_waypoint b on b.id = s.b_id where s.map_id = ?", (rs, i) -> Math.hypot(
                (rs.getDouble("bx") - rs.getDouble("ax")) * 20, (rs.getDouble("by") - rs.getDouble("ay")) * 10), mapEg)
                .stream().mapToDouble(Double::doubleValue).sum();
    }
}
