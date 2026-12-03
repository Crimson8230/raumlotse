package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Feature 027: placing and attaching a display never changes existing map data (US4, FR-041). */
class FloorDisplayPlacementIntegrationTest extends FloorDisplayIntegrationSupport {

    private String base(UUID map, UUID display) {
        return "/api/maps/" + map + "/floor-displays/" + display;
    }

    private org.springframework.test.web.servlet.ResultActions putJson(String url, String body, UUID actorId) throws Exception {
        return mvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(body).with(actor(actorId)).with(csrf()));
    }

    @Test
    void placeMoveAndRemoveKeepAllExistingMapDataUntouched() throws Exception {
        UUID wp = waypoint(mapEg, 0.5, 0.5);
        UUID display = display(floorEg, "Aufzugsflur");
        UUID roomA = room("A.101", floorEg);
        roomAt(mapEg, roomA, wp, 0.5, 0.5);
        var before = snapshotMapTables();

        putJson(base(mapEg, display) + "/placement", "{\"x\":0.4,\"y\":0.2}", admin).andExpect(status().isCreated());
        putJson(base(mapEg, display) + "/placement", "{\"x\":0.45,\"y\":0.25}", admin).andExpect(status().isOk());
        attachDisplay(mapEg, display, wp);
        mvc.perform(get("/api/maps/" + mapEg + "/floor-displays").with(actor(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.placed.length()").value(1))
                .andExpect(jsonPath("$.placed[0].id").value(display.toString()))
                .andExpect(jsonPath("$.placed[0].x").value(0.45))
                .andExpect(jsonPath("$.placed[0].waypointId").value(wp.toString()))
                .andExpect(jsonPath("$.placed[0].pathStatus").value("OK"))
                .andExpect(jsonPath("$.unplaced.length()").value(0));
        assertThat(snapshotMapTables()).isEqualTo(before);

        // moving keeps the attachment
        putJson(base(mapEg, display) + "/placement", "{\"x\":0.1,\"y\":0.1}", admin).andExpect(status().isOk());
        mvc.perform(get("/api/maps/" + mapEg + "/floor-displays").with(actor(user)))
                .andExpect(jsonPath("$.placed[0].waypointId").value(wp.toString()));

        mvc.perform(delete(base(mapEg, display) + "/path-attachment").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapEg + "/floor-displays").with(actor(user)))
                .andExpect(jsonPath("$.placed[0].pathStatus").value("NOT_ATTACHED"));
        attachDisplay(mapEg, display, wp);
        // removing the placement also releases the attachment
        mvc.perform(delete(base(mapEg, display) + "/placement").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapEg + "/floor-displays").with(actor(user)))
                .andExpect(jsonPath("$.placed.length()").value(0))
                .andExpect(jsonPath("$.unplaced.length()").value(1))
                .andExpect(jsonPath("$.unplaced[0].name").value("Aufzugsflur"));
        assertThat(snapshotMapTables()).isEqualTo(before);
    }

    @Test
    void validationRules() throws Exception {
        UUID display = display(floorEg, "A");
        UUID wpEg = waypoint(mapEg, 0.5, 0.5);
        UUID wpOg = waypoint(mapOg, 0.5, 0.5);
        putJson(base(mapEg, display) + "/placement", "{\"x\":1.2,\"y\":0.5}", admin).andExpect(status().isUnprocessableContent());
        putJson(base(mapEg, display) + "/placement", "{\"x\":-0.1,\"y\":0.5}", admin).andExpect(status().isUnprocessableContent());
        // map of another floor
        putJson(base(mapOg, display) + "/placement", "{\"x\":0.5,\"y\":0.5}", admin).andExpect(status().isConflict());
        // attach before placing
        putJson(base(mapEg, display) + "/path-attachment", "{\"waypointId\":\"" + wpEg + "\"}", admin).andExpect(status().isConflict());
        placeDisplay(mapEg, display, 0.3, 0.3);
        // waypoint of another map
        putJson(base(mapEg, display) + "/path-attachment", "{\"waypointId\":\"" + wpOg + "\"}", admin).andExpect(status().isConflict());
        putJson(base(mapEg, display) + "/path-attachment", "{\"waypointId\":\"" + UUID.randomUUID() + "\"}", admin)
                .andExpect(status().isNotFound());
        putJson(base(mapEg, UUID.randomUUID()) + "/placement", "{\"x\":0.5,\"y\":0.5}", admin).andExpect(status().isNotFound());
        putJson(base(UUID.randomUUID(), display) + "/placement", "{\"x\":0.5,\"y\":0.5}", admin).andExpect(status().isNotFound());
        mvc.perform(delete(base(mapEg, UUID.randomUUID()) + "/placement").with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void readIsOpenToSignedInUsersAndWritingNeedsMapManagement() throws Exception {
        UUID display = display(floorEg, "A");
        mvc.perform(get("/api/maps/" + mapEg + "/floor-displays").with(actor(user))).andExpect(status().isOk());
        mvc.perform(get("/api/maps/" + mapEg + "/floor-displays")).andExpect(status().is4xxClientError());
        putJson(base(mapEg, display) + "/placement", "{\"x\":0.5,\"y\":0.5}", user).andExpect(status().isForbidden());
        mvc.perform(delete(base(mapEg, display) + "/placement").with(actor(user)).with(csrf())).andExpect(status().isForbidden());
        putJson(base(mapEg, display) + "/path-attachment", "{\"waypointId\":\"" + UUID.randomUUID() + "\"}", user)
                .andExpect(status().isForbidden());
    }

    @Test
    void mapListShowsUnplacedDisplaysOfTheFloorOnly() throws Exception {
        display(floorEg, "A");
        display(floorOg, "B");
        mvc.perform(get("/api/maps/" + mapEg + "/floor-displays").with(actor(user)))
                .andExpect(jsonPath("$.unplaced.length()").value(1)).andExpect(jsonPath("$.unplaced[0].name").value("A"))
                .andExpect(jsonPath("$.placed.length()").value(0));
    }
}
