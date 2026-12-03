package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Feature 027, SC-010: meters and seconds of the floor display equal the routing results of feature 024. */
class FloorDisplayRoutingParityIntegrationTest extends FloorDisplayIntegrationSupport {

    private static final AtomicInteger NEXT_CLIENT = new AtomicInteger(1);

    @Test
    void metersAndSecondsMatchTheRoutesOfTheRoutingApiAndMovingTheDisplayChangesThem() throws Exception {
        // a corridor with a branch: here (0.5,0.5) - a (0.2,0.5), b (0.8,0.5); b - c (0.8,0.2); a - d (0.2,0.8)
        UUID here = waypoint(mapEg, 0.5, 0.5);
        UUID a = waypoint(mapEg, 0.2, 0.5);
        UUID b = waypoint(mapEg, 0.8, 0.5);
        UUID c = waypoint(mapEg, 0.8, 0.2);
        UUID d = waypoint(mapEg, 0.2, 0.8);
        segment(mapEg, a, here);
        segment(mapEg, here, b);
        segment(mapEg, b, c);
        segment(mapEg, a, d);
        UUID viewer = room("Betrachter", floorEg);
        roomAt(mapEg, viewer, here, 0.5, 0.5);

        Map<String, UUID> rooms = new LinkedHashMap<>();
        double[][] spots = {{0.2, 0.5}, {0.8, 0.5}, {0.8, 0.2}, {0.2, 0.8}, {0.5, 0.5}};
        UUID[] wps = {a, b, c, d, here};
        for (int i = 0; i < 5; i++) {
            UUID r = room("Raum " + (i + 1), floorEg);
            roomAt(mapEg, r, wps[i], spots[i][0], spots[i][1]);
            rooms.put("Raum " + (i + 1), r);
        }
        UUID display = display(floorEg, "Aufzugsflur");
        String token = token(display);
        displayAt(mapEg, display, here, 0.5, 0.5);

        String before = feedBody(token);
        for (var room : rooms.entrySet()) {
            var route = route(viewer, room.getValue());
            assertThat(num(before, "$.rooms[?(@.name=='" + room.getKey() + "')].route.meters"))
                    .as(room.getKey()).isEqualTo(route.meters);
            assertThat((int) num(before, "$.rooms[?(@.name=='" + room.getKey() + "')].route.seconds"))
                    .as(room.getKey()).isEqualTo(route.seconds);
        }

        // moving the display marker to the south turns the viewer around: the west room is now on the right
        String westDirectionBefore = first(before, "$.rooms[?(@.name=='Raum 1')].route.direction").toString();
        placeDisplay(mapEg, display, 0.5, 0.8);
        String after = feedBody(token);
        String westDirectionAfter = first(after, "$.rooms[?(@.name=='Raum 1')].route.direction").toString();
        assertThat(westDirectionBefore).isEqualTo("LEFT");
        assertThat(westDirectionAfter).isEqualTo("RIGHT");
        // meters do not depend on the facing direction
        assertThat(num(after, "$.rooms[?(@.name=='Raum 1')].route.meters"))
                .isEqualTo(num(before, "$.rooms[?(@.name=='Raum 1')].route.meters"));
    }

    private static Object first(String body, String path) {
        return ((java.util.List<?>) JsonPath.read(body, path)).get(0);
    }

    private static double num(String body, String path) {
        return ((Number) first(body, path)).doubleValue();
    }

    private record Route(double meters, int seconds) {
    }

    private Route route(UUID from, UUID to) throws Exception {
        String body = mvc.perform(get("/api/routes").param("fromRoomId", from.toString()).param("toRoomId", to.toString())
                        .with(actor(user)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return new Route(((Number) JsonPath.read(body, "$.distanceMeters")).doubleValue(), JsonPath.read(body, "$.walkingSeconds"));
    }

    private String feedBody(String token) throws Exception {
        return mvc.perform(get("/api/floor-display").header("Authorization", "Bearer " + token).with(r -> {
            r.setRemoteAddr("10.70.0." + NEXT_CLIENT.getAndIncrement());
            return r;
        })).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
