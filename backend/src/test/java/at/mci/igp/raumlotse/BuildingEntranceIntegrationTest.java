package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Feature 028: setting, moving, attaching and removing the entrance (US2); only the entrance row changes. */
class BuildingEntranceIntegrationTest extends EntranceIntegrationSupport {

    private String body(double x, double y) {
        return "{\"x\":" + x + ",\"y\":" + y + "}";
    }

    @Test
    void setMoveAndReadTheEntrance() throws Exception {
        mvc.perform(get("/api/maps/" + mapEg + "/entrance").with(actor(user))).andExpect(status().isNoContent());

        mvc.perform(put("/api/maps/" + mapEg + "/entrance").contentType(MediaType.APPLICATION_JSON)
                        .content(body(0.1, 0.5)).with(actor(admin)).with(csrf()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.buildingId").value(building.toString()))
                .andExpect(jsonPath("$.mapId").value(mapEg.toString()))
                .andExpect(jsonPath("$.attached").value(false));

        mvc.perform(put("/api/maps/" + mapEg + "/entrance").contentType(MediaType.APPLICATION_JSON)
                        .content(body(0.2, 0.4)).with(actor(admin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.x").value(0.2));

        mvc.perform(get("/api/maps/" + mapEg + "/entrance").with(actor(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.x").value(0.2))
                .andExpect(jsonPath("$.y").value(0.4));
        assertThat(db.queryForObject("select count(*) from building_entrance", Long.class)).isEqualTo(1);
    }

    @Test
    void entranceOnlyOnTheGroundFloor() throws Exception {
        mvc.perform(put("/api/maps/" + mapOg + "/entrance").contentType(MediaType.APPLICATION_JSON)
                        .content(body(0.1, 0.5)).with(actor(admin)).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ENTRANCE_NOT_GROUND_FLOOR"));
        assertThat(db.queryForObject("select count(*) from building_entrance", Long.class)).isZero();
    }

    @Test
    void secondEntranceOnAnotherGroundFloorMapOfTheBuildingIsRejected() throws Exception {
        setEntrance(mapEg, 0.1, 0.5);
        // floor positions are not unique: a second floor at position 0 must not get a second entrance
        db.update("update floor set position = 0 where id = ?", floorOg);
        mvc.perform(put("/api/maps/" + mapOg + "/entrance").contentType(MediaType.APPLICATION_JSON)
                        .content(body(0.3, 0.5)).with(actor(admin)).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ENTRANCE_EXISTS"));
    }

    @Test
    void positionMustBeAFractionAndMapMustExist() throws Exception {
        for (String bad : new String[] {body(1.2, 0.5), body(0.5, -0.1), "{\"x\":0.5}"}) {
            mvc.perform(put("/api/maps/" + mapEg + "/entrance").contentType(MediaType.APPLICATION_JSON)
                            .content(bad).with(actor(admin)).with(csrf()))
                    .andExpect(status().isUnprocessableEntity());
        }
        mvc.perform(put("/api/maps/" + UUID.randomUUID() + "/entrance").contentType(MediaType.APPLICATION_JSON)
                        .content(body(0.1, 0.5)).with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void attachMoveKeepsAttachmentAndDetachReleasesIt() throws Exception {
        UUID wp = waypoint(mapEg, 0.5, 0.5);
        setEntrance(mapEg, 0.1, 0.5);
        mvc.perform(put("/api/maps/" + mapEg + "/entrance/path-attachment").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"waypointId\":\"" + wp + "\"}").with(actor(admin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attached").value(true))
                .andExpect(jsonPath("$.waypointId").value(wp.toString()));

        setEntrance(mapEg, 0.2, 0.2);
        mvc.perform(get("/api/maps/" + mapEg + "/entrance").with(actor(user)))
                .andExpect(jsonPath("$.attached").value(true));

        mvc.perform(delete("/api/maps/" + mapEg + "/entrance/path-attachment").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapEg + "/entrance").with(actor(user)))
                .andExpect(jsonPath("$.attached").value(false));
    }

    @Test
    void attachmentNeedsAnEntranceAndAWaypointOfThisMap() throws Exception {
        UUID wp = waypoint(mapEg, 0.5, 0.5);
        UUID other = waypoint(mapOg, 0.5, 0.5);
        mvc.perform(put("/api/maps/" + mapEg + "/entrance/path-attachment").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"waypointId\":\"" + wp + "\"}").with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
        setEntrance(mapEg, 0.1, 0.5);
        mvc.perform(put("/api/maps/" + mapEg + "/entrance/path-attachment").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"waypointId\":\"" + other + "\"}").with(actor(admin)).with(csrf()))
                .andExpect(status().isConflict());
        mvc.perform(put("/api/maps/" + mapEg + "/entrance/path-attachment").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"waypointId\":\"" + UUID.randomUUID() + "\"}").with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/maps/" + mapOg + "/entrance/path-attachment").with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    void removeEntrance() throws Exception {
        mvc.perform(delete("/api/maps/" + mapEg + "/entrance").with(actor(admin)).with(csrf()))
                .andExpect(status().isNotFound());
        setEntrance(mapEg, 0.1, 0.5);
        mvc.perform(delete("/api/maps/" + mapEg + "/entrance").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/maps/" + mapEg + "/entrance").with(actor(user))).andExpect(status().isNoContent());
    }

    @Test
    void writingNeedsMapManagePermissionReadingNeedsLogin() throws Exception {
        mvc.perform(put("/api/maps/" + mapEg + "/entrance").contentType(MediaType.APPLICATION_JSON)
                        .content(body(0.1, 0.5)).with(actor(user)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/maps/" + mapEg + "/entrance").with(actor(user)).with(csrf()))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/maps/" + mapEg + "/entrance")).andExpect(status().isUnauthorized());
    }

    @Test
    void entranceOperationsOnlyChangeTheEntranceRow() throws Exception {
        UUID wp = waypoint(mapEg, 0.5, 0.5);
        Map<String, String> before = snapshotMapTables();
        setEntrance(mapEg, 0.1, 0.5);
        attachEntrance(mapEg, wp);
        setEntrance(mapEg, 0.2, 0.5);
        mvc.perform(delete("/api/maps/" + mapEg + "/entrance/path-attachment").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/maps/" + mapEg + "/entrance").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(snapshotMapTables()).isEqualTo(before);
    }
}
