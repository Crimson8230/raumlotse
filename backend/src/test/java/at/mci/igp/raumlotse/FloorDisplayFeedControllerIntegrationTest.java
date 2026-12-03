package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Feature 027: the floor display feed by display token (US1, US3, US6 isolation, FR-001..007). */
class FloorDisplayFeedControllerIntegrationTest extends FloorDisplayIntegrationSupport {

    private static final AtomicInteger NEXT_CLIENT = new AtomicInteger(1);

    private String client;
    private UUID wpWest;
    private UUID wpHere;
    private UUID wpEast;
    private UUID display;
    private String token;

    @BeforeEach
    void floor() throws Exception {
        client = "10.40.0." + NEXT_CLIENT.getAndIncrement();
        // corridor y = 0.5, 20 m wide map: x 0.2 / 0.5 / 0.8 are 6 m apart
        wpWest = waypoint(mapEg, 0.2, 0.5);
        wpHere = waypoint(mapEg, 0.5, 0.5);
        wpEast = waypoint(mapEg, 0.8, 0.5);
        segment(mapEg, wpWest, wpHere);
        segment(mapEg, wpHere, wpEast);
        display = display(floorEg, "Aufzugsflur");
        token = token(display);
    }

    private MockHttpServletRequestBuilder feed(String bearer) {
        var request = get("/api/floor-display").with(r -> {
            r.setRemoteAddr(client);
            return r;
        });
        return bearer == null ? request : request.header("Authorization", "Bearer " + bearer);
    }

    private void reservation(UUID room, String title, long startOffsetSeconds, long durationSeconds, String status) {
        UUID arrangement = db.query("select id from seating_arrangement where room_id = ?", (rs, i) -> rs.getObject(1, UUID.class), room)
                .stream().findFirst().orElseGet(() -> {
                    UUID created = UUID.randomUUID();
                    db.update("insert into seating_arrangement(id,room_id,name,max_capacity) values (?,?,?,?)", created, room, "Theater", 30);
                    return created;
                });
        var start = java.time.Instant.now().plusSeconds(startOffsetSeconds);
        db.update("""
                insert into reservation(id,room_id,seating_arrangement_id,start_time,end_time,status,expected_attendees,
                    reserved_for,created_by,note,event_title)
                values (?,?,?,?,?,?,5,'Maria Muster','Maria Muster','geheime Notiz',?)""",
                UUID.randomUUID(), room, arrangement, java.sql.Timestamp.from(start),
                java.sql.Timestamp.from(start.plusSeconds(durationSeconds)), status, title);
    }

    @Test
    void feedListsActiveRoomsOfTheFloorNaturallySortedWithStatusAndTitlesButNoPersonalData() throws Exception {
        UUID r10 = room("A.10", floorEg);
        UUID r2 = room("A.2", floorEg);
        UUID inactive = room("A.99", floorEg);
        db.update("update room set status = 'INACTIVE' where id = ?", inactive);
        reservation(r2, "Statistik I", -600, 3600, "RESERVED");
        reservation(r2, "Statistik II", 7200, 3600, "RESERVED");
        reservation(roomOg, "Anderer Stock Titel", -600, 3600, "RESERVED");

        String body = mvc.perform(feed(token)).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.buildingName").value("Haus A")).andExpect(jsonPath("$.floorName").value("EG"))
                .andExpect(jsonPath("$.display.name").value("Aufzugsflur"))
                .andExpect(jsonPath("$.rooms[0].name").value("A.2")).andExpect(jsonPath("$.rooms[1].name").value("A.10"))
                .andExpect(jsonPath("$.rooms[2].name").value("R-EG"))
                .andExpect(jsonPath("$.rooms.length()").value(3))
                .andExpect(jsonPath("$.rooms[0].status").value("RESERVED"))
                .andExpect(jsonPath("$.rooms[0].current.title").value("Statistik I"))
                .andExpect(jsonPath("$.rooms[0].next.title").value("Statistik II"))
                .andExpect(jsonPath("$.rooms[1].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.rooms[1].current").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain("Anderer Stock", "R-OG", "A.99", "Maria", "Muster", "geheime", "createdBy",
                "reservedFor", "note", token);
        assertThat(r10).isNotNull();
    }

    @Test
    void aReservationWithoutPublicTitleHasANullTitle() throws Exception {
        UUID r = room("A.1", floorEg);
        reservation(r, null, -600, 3600, "RESERVED");
        mvc.perform(feed(token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.rooms[?(@.name=='A.1')].current.title").value(org.hamcrest.Matchers.contains((Object) null)));
    }

    @Test
    void withoutLocationTheFeedWorksWithoutRoutesAndNamesTheReason() throws Exception {
        room("A.1", floorEg);
        mvc.perform(feed(token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.display.pathStatus").value("NOT_PLACED"))
                .andExpect(jsonPath("$.rooms[0].route").doesNotExist())
                .andExpect(jsonPath("$.rooms[0].routeReason").value("NOT_PLACED"));
        placeDisplay(mapEg, display, 0.5, 0.3);
        mvc.perform(feed(token)).andExpect(jsonPath("$.display.pathStatus").value("NOT_ATTACHED"))
                .andExpect(jsonPath("$.rooms[0].routeReason").value("NOT_ATTACHED"));
    }

    @Test
    void placedAndAttachedDisplayGivesDirectionMetersAndSecondsPerRoom() throws Exception {
        UUID west = room("A.1", floorEg);
        UUID east = room("A.2", floorEg);
        UUID unattached = room("A.3", floorEg);
        roomAt(mapEg, west, wpWest, 0.2, 0.5);
        roomAt(mapEg, east, wpEast, 0.8, 0.5);
        displayAt(mapEg, display, wpHere, 0.5, 0.5);

        mvc.perform(feed(token)).andExpect(status().isOk())
                .andExpect(jsonPath("$.display.pathStatus").value("OK"))
                .andExpect(jsonPath("$.rooms[0].name").value("A.1"))
                .andExpect(jsonPath("$.rooms[0].route.direction").value("LEFT"))
                .andExpect(jsonPath("$.rooms[0].route.meters").value(6.0))
                .andExpect(jsonPath("$.rooms[0].route.seconds").value(5))
                .andExpect(jsonPath("$.rooms[1].route.direction").value("RIGHT"))
                .andExpect(jsonPath("$.rooms[2].route").doesNotExist())
                .andExpect(jsonPath("$.rooms[2].routeReason").value("ROOM_NOT_ATTACHED"));
        assertThat(unattached).isNotNull();
    }

    @Test
    void aTokenOfAnotherFloorsDisplayYieldsOnlyItsOwnFloor() throws Exception {
        room("A.1", floorEg);
        UUID other = display(floorOg, "Oben");
        String otherToken = token(other);
        room("B.1", floorOg);

        mvc.perform(feed(token)).andExpect(jsonPath("$.floorName").value("EG"))
                .andExpect(jsonPath("$.rooms[?(@.name=='B.1')]").isEmpty());
        mvc.perform(feed(otherToken)).andExpect(jsonPath("$.floorName").value("1. OG"))
                .andExpect(jsonPath("$.rooms[?(@.name=='A.1')]").isEmpty());
    }

    @Test
    void roomTokensAndFloorTokensDoNotOpenEachOthersFeeds() throws Exception {
        String roomToken = com.jayway.jsonpath.JsonPath.read(mvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/admin/rooms/" + roomEg + "/display-token")
                        .with(actor(admin)).with(csrf())).andReturn().getResponse().getContentAsString(), "$.token");
        mvc.perform(feed(roomToken)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/door-sign").header("Authorization", "Bearer " + token).with(r -> {
            r.setRemoteAddr(client);
            return r;
        })).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownMissingRevokedAndRotatedTokensGetTheSameUnauthorizedAnswer() throws Exception {
        mvc.perform(delete("/api/admin/floor-displays/" + display + "/token").with(actor(admin)).with(csrf()))
                .andExpect(status().isNoContent());
        String revoked = mvc.perform(feed(token)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("DISPLAY_UNAUTHORIZED")).andReturn().getResponse().getContentAsString();
        String unknown = mvc.perform(feed("gibt-es-nicht")).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String missing = mvc.perform(feed(null)).andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(unknown).isEqualTo(revoked);
        assertThat(missing).isEqualTo(revoked);

        String first = token(display);
        String second = token(display);
        mvc.perform(feed(first)).andExpect(status().isUnauthorized());
        mvc.perform(feed(second)).andExpect(status().isOk());
    }

    @Test
    void repeatedWrongTokensAreRateLimitedPerClient() throws Exception {
        int limited = 0;
        for (int i = 0; i < 40; i++) {
            var result = mvc.perform(feed("falsch-" + i)).andReturn().getResponse();
            if (result.getStatus() == 429) {
                limited++;
                assertThat(result.getHeader("Retry-After")).isNotBlank();
            }
        }
        assertThat(limited).isPositive();
        client = "10.99.88.77";
        mvc.perform(feed("falsch")).andExpect(status().isUnauthorized());
    }

    @Test
    void feedIsReachableWithoutSessionAndDoesNotNeedCsrf() throws Exception {
        mvc.perform(feed(token)).andExpect(status().isOk());
    }
}
