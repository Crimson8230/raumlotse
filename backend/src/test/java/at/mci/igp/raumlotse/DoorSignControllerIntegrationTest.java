package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import at.mci.igp.raumlotse.dto.NeighborsResponse;
import at.mci.igp.raumlotse.service.RoutingService;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Feature 026: the door-sign feed by display token, the in-app feed by session and the short check-in link. */
class DoorSignControllerIntegrationTest extends MapIntegrationSupport {

    private static final AtomicInteger NEXT_CLIENT = new AtomicInteger(1);

    @MockitoBean
    RoutingService routing;

    private String client;

    @BeforeEach
    void freshClient() {
        client = "10.20.30." + NEXT_CLIENT.getAndIncrement();
        when(routing.neighbors(any())).thenAnswer(i -> new NeighborsResponse(i.getArgument(0), true, null, List.of()));
    }

    private MockHttpServletRequestBuilder feed(String token) {
        var request = get("/api/door-sign").with(r -> {
            r.setRemoteAddr(client);
            return r;
        });
        return token == null ? request : request.header("Authorization", "Bearer " + token);
    }

    private String tokenFor(UUID room) throws Exception {
        String body = mvc.perform(put("/api/admin/rooms/" + room + "/display-token").with(actor(admin)).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private void reservation(UUID room, String title) {
        UUID arrangement = UUID.randomUUID();
        db.update("insert into seating_arrangement(id,room_id,name,max_capacity) values (?,?,?,?)", arrangement, room, "Theater", 30);
        var start = java.time.Instant.now().minusSeconds(600);
        db.update("""
                insert into reservation(id,room_id,seating_arrangement_id,start_time,end_time,status,expected_attendees,
                    reserved_for,created_by,note,event_title)
                values (?,?,?,?,?,'RESERVED',5,'Maria Muster','Maria Muster','geheime Notiz',?)""",
                UUID.randomUUID(), room, arrangement, java.sql.Timestamp.from(start),
                java.sql.Timestamp.from(start.plusSeconds(3600)), title);
    }

    @Test
    void validTokenReturnsOnlyThatRoomWithoutPersonalData() throws Exception {
        reservation(roomEg, "Statistik I");
        reservation(roomOg, "Anderer Raum Titel");
        String token = tokenFor(roomEg);

        String body = mvc.perform(feed(token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.room.name").value("R-EG"))
                .andExpect(jsonPath("$.current.title").value("Statistik I"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("Anderer Raum", "R-OG", "Maria", "Muster", "geheime", "createdBy", "reservedFor", token);
    }

    @Test
    void aTokenOfOneRoomNeverYieldsAnotherRoom() throws Exception {
        String tokenEg = tokenFor(roomEg);
        String tokenOg = tokenFor(roomOg);
        mvc.perform(feed(tokenEg)).andExpect(jsonPath("$.room.name").value("R-EG"));
        mvc.perform(feed(tokenOg)).andExpect(jsonPath("$.room.name").value("R-OG"));
    }

    @Test
    void unknownMissingAndRevokedTokensGetTheSameUnauthorizedAnswer() throws Exception {
        String token = tokenFor(roomEg);
        mvc.perform(delete("/api/admin/rooms/" + roomEg + "/display-token").with(actor(admin)).with(csrf())).andExpect(status().isNoContent());

        String revoked = mvc.perform(feed(token)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("DISPLAY_UNAUTHORIZED")).andReturn().getResponse().getContentAsString();
        String unknown = mvc.perform(feed("gibt-es-nicht")).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String missing = mvc.perform(feed(null)).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(unknown).isEqualTo(revoked);
        assertThat(missing).isEqualTo(revoked);
    }

    @Test
    void rotationInvalidatesTheOldTokenAtOnce() throws Exception {
        String first = tokenFor(roomEg);
        String second = tokenFor(roomEg);
        mvc.perform(feed(first)).andExpect(status().isUnauthorized());
        mvc.perform(feed(second)).andExpect(status().isOk());
    }

    @Test
    void repeatedWrongTokensAreRateLimited() throws Exception {
        int limited = 0;
        for (int i = 0; i < 40; i++) {
            var result = mvc.perform(feed("falsch-" + i)).andReturn().getResponse();
            if (result.getStatus() == 429) {
                limited++;
                assertThat(result.getHeader("Retry-After")).isNotBlank();
            }
        }
        assertThat(limited).isPositive();
        // The block is per client: another client still gets a normal answer.
        client = "10.99.99.99";
        mvc.perform(feed("falsch")).andExpect(status().isUnauthorized());
    }

    @Test
    void signedInUsersGetTheFeedOfARoomInTheApp() throws Exception {
        mvc.perform(get("/api/rooms/" + roomEg + "/door-sign").with(actor(user)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.room.name").value("R-EG"));
        mvc.perform(get("/api/rooms/" + roomEg + "/door-sign")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/rooms/" + UUID.randomUUID() + "/door-sign").with(actor(user))).andExpect(status().isNotFound());
    }

    @Test
    void shortCheckInLinkRedirectsWithoutSession() throws Exception {
        db.update("update room set check_in_code='AbCdEf' where id=?", roomEg);
        mvc.perform(get("/api/c/AbCdEf").with(r -> {
            r.setRemoteAddr(client);
            return r;
        })).andExpect(status().isFound()).andExpect(header().string("Location", "/rooms/" + roomEg + "/check-in?method=qr"));
        mvc.perform(get("/api/c/ZZZZZZ").with(r -> {
            r.setRemoteAddr(client);
            return r;
        })).andExpect(status().isNotFound());
        mvc.perform(get("/api/c/x").with(r -> {
            r.setRemoteAddr(client);
            return r;
        })).andExpect(status().isNotFound());
    }

    @Test
    void rateLimitUsesTheAddressTheProxyAppendedNotWhatTheClientMadeUp() throws Exception {
        int limited = 0;
        for (int i = 0; i < 40; i++) {
            var response = mvc.perform(get("/api/door-sign").header("Authorization", "Bearer falsch-" + i)
                    .header("X-Forwarded-For", "erfunden-" + i + ", 203.0.113." + (NEXT_CLIENT.get() % 200))
                    .with(r -> {
                        r.setRemoteAddr("10.77.77.77");
                        return r;
                    })).andReturn().getResponse();
            if (response.getStatus() == 429) limited++;
        }
        assertThat(limited).isPositive();
    }
}
