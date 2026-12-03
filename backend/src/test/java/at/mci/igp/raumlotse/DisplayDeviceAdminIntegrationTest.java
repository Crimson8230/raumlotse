package at.mci.igp.raumlotse;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Feature 026: administrators list devices and pair them with rooms by friendly ID. */
class DisplayDeviceAdminIntegrationTest extends MapIntegrationSupport {

    private void device(String friendly, String deviceId) {
        db.update("insert into display_device(id,device_id,friendly_id,access_token_hash,created_at,battery_voltage) values (?,?,?,?,now(),3.95)",
                UUID.randomUUID(), deviceId, friendly, "a".repeat(64));
    }

    private String body(UUID room) {
        return "{\"roomId\":\"" + room + "\"}";
    }

    @Test
    void listsDevicesWithStateAndRoomButNeverSecrets() throws Exception {
        device("A1B2C3", "AA:BB:CC:00:00:01");
        device("D4E5F6", "AA:BB:CC:00:00:02");
        mvc.perform(put("/api/admin/display-devices/A1B2C3/room").with(actor(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body(roomEg))).andExpect(status().isNoContent());

        String json = mvc.perform(get("/api/admin/display-devices").with(actor(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.friendlyId=='A1B2C3')].state").value("PAIRED"))
                .andExpect(jsonPath("$[?(@.friendlyId=='A1B2C3')].roomName").value("R-EG"))
                .andExpect(jsonPath("$[?(@.friendlyId=='D4E5F6')].state").value("UNPAIRED"))
                .andExpect(jsonPath("$[?(@.friendlyId=='A1B2C3')].batteryVoltage").value(3.95))
                .andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(json).doesNotContain("accessToken", "access_token", "aaaaaaaa");
    }

    @Test
    void pairingCreatesTheRoomsTokenAndUnpairingClearsTheRoom() throws Exception {
        device("A1B2C3", "AA:BB:CC:00:00:01");
        mvc.perform(put("/api/admin/display-devices/a1b2c3/room").with(actor(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body(roomEg))).andExpect(status().isNoContent());
        org.assertj.core.api.Assertions.assertThat(db.queryForObject(
                "select count(*) from display_token where room_id=? and revoked_at is null", Integer.class, roomEg)).isEqualTo(1);

        mvc.perform(delete("/api/admin/display-devices/A1B2C3/room").with(actor(admin)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/display-devices").with(actor(admin))).andExpect(jsonPath("$[0].state").value("UNPAIRED"));
    }

    @Test
    void stateIsNotAuthorizedWhileTheRoomHasNoActiveToken() throws Exception {
        device("A1B2C3", "AA:BB:CC:00:00:01");
        mvc.perform(put("/api/admin/display-devices/A1B2C3/room").with(actor(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body(roomEg))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/rooms/" + roomEg + "/display-token").with(actor(admin)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/admin/display-devices").with(actor(admin))).andExpect(jsonPath("$[0].state").value("NOT_AUTHORIZED"));
    }

    @Test
    void unknownDeviceOrRoomIsNotFoundAndBadBodiesAreRejected() throws Exception {
        device("A1B2C3", "AA:BB:CC:00:00:01");
        mvc.perform(put("/api/admin/display-devices/ZZZZZZ/room").with(actor(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body(roomEg))).andExpect(status().isNotFound());
        mvc.perform(put("/api/admin/display-devices/A1B2C3/room").with(actor(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body(UUID.randomUUID()))).andExpect(status().isNotFound());
        mvc.perform(put("/api/admin/display-devices/A1B2C3/room").with(actor(admin)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isBadRequest());
        mvc.perform(delete("/api/admin/display-devices/ZZZZZZ/room").with(actor(admin)).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void nonAdministratorsAreDenied() throws Exception {
        device("A1B2C3", "AA:BB:CC:00:00:01");
        mvc.perform(get("/api/admin/display-devices").with(actor(user))).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/display-devices/A1B2C3/room").with(actor(user)).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body(roomEg))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/display-devices/A1B2C3/room").with(actor(user)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/display-devices")).andExpect(status().isUnauthorized());
    }
}
