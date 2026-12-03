package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Feature 027: a floor with 40 rooms answers well within the one-minute refresh (plan: below 300 ms warm). */
class FloorDisplayPerformanceIntegrationTest extends FloorDisplayIntegrationSupport {

    @Test
    void feedForFortyRoomsIsFast() throws Exception {
        UUID previous = waypoint(mapEg, 0.05, 0.5);
        UUID first = previous;
        for (int i = 1; i <= 40; i++) {
            UUID next = waypoint(mapEg, 0.05 + i * 0.022, 0.5);
            segment(mapEg, previous, next);
            UUID room = room("A." + i, floorEg);
            roomAt(mapEg, room, next, 0.05 + i * 0.022, 0.5);
            previous = next;
        }
        UUID display = display(floorEg, "Lang");
        String token = token(display);
        displayAt(mapEg, display, first, 0.05, 0.5);

        long best = Long.MAX_VALUE;
        for (int i = 0; i < 6; i++) {
            int n = i;
            long start = System.nanoTime();
            mvc.perform(get("/api/floor-display").header("Authorization", "Bearer " + token).with(r -> {
                r.setRemoteAddr("10.80.0." + (n + 1));
                return r;
            })).andExpect(status().isOk()).andExpect(jsonPath("$.rooms.length()").value(41));
            best = Math.min(best, (System.nanoTime() - start) / 1_000_000);
        }
        assertThat(best).as("best of six warm calls in ms").isLessThan(300);
    }
}
