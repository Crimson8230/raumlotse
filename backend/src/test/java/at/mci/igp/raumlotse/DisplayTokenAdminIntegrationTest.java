package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Feature 026, US3: administrators create, show, rotate and revoke the display token of a room. */
class DisplayTokenAdminIntegrationTest extends MapIntegrationSupport {

    private String url(UUID room) {
        return "/api/admin/rooms/" + room + "/display-token";
    }

    private String create(UUID room) throws Exception {
        String body = mvc.perform(put(url(room)).with(actor(admin)).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    @Test
    void createShowsTheSecretOnceAndStoresOnlyItsHash() throws Exception {
        String secret = create(roomEg);

        mvc.perform(get(url(roomEg)).with(actor(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.token").doesNotExist());
        String stored = db.queryForObject("select token_hash from display_token where room_id=? and revoked_at is null", String.class, roomEg);
        assertThat(stored).hasSize(64).isNotEqualTo(secret);
        assertThat(db.queryForObject("select count(*) from display_token where token_hash like ?", Integer.class, "%" + secret + "%")).isZero();
    }

    @Test
    void statusWithoutTokenIsInactive() throws Exception {
        mvc.perform(get(url(roomEg)).with(actor(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void rotateReplacesTheTokenAndRevokeRemovesIt() throws Exception {
        String first = create(roomEg);
        String second = create(roomEg);
        assertThat(second).isNotEqualTo(first);
        assertThat(db.queryForObject("select count(*) from display_token where room_id=? and revoked_at is null", Integer.class, roomEg)).isEqualTo(1);
        assertThat(db.queryForObject("select count(*) from display_token where room_id=? and revoked_at is not null", Integer.class, roomEg)).isEqualTo(1);

        mvc.perform(delete(url(roomEg)).with(actor(admin)).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get(url(roomEg)).with(actor(admin))).andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void nonAdministratorsAreDenied() throws Exception {
        mvc.perform(put(url(roomEg)).with(actor(user)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get(url(roomEg)).with(actor(user))).andExpect(status().isForbidden());
        mvc.perform(delete(url(roomEg)).with(actor(user)).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(get(url(roomEg))).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownRoomIsNotFound() throws Exception {
        mvc.perform(put(url(UUID.randomUUID())).with(actor(admin)).with(csrf())).andExpect(status().isNotFound());
    }
}
