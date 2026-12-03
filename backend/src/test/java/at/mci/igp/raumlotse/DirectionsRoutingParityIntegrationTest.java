package at.mci.igp.raumlotse;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** FR-009: distance and time of the directions equal the route of feature 024 from a room at the entrance. */
class DirectionsRoutingParityIntegrationTest extends EntranceIntegrationSupport {

    @Test
    void metersAndSecondsMatchTheRouteEndpointOnOneAndAcrossFloors() throws Exception {
        UUID a = waypoint(mapEg, 0.1, 0.5);
        UUID b = waypoint(mapEg, 0.6, 0.5);
        UUID c = waypoint(mapEg, 0.6, 0.2);
        segment(mapEg, a, b);
        segment(mapEg, b, c);
        UUID up1 = waypoint(mapOg, 0.6, 0.5);
        UUID up2 = waypoint(mapOg, 0.9, 0.3);
        segment(mapOg, up1, up2);
        UUID stairs = connection("Treppe A", "STAIRS");
        attachPoint(mapEg, connectionPoint(stairs, mapEg, 0.6, 0.5), b);
        attachPoint(mapOg, connectionPoint(stairs, mapOg, 0.6, 0.5), up1);
        UUID atEntrance = room("Am Eingang", floorEg);
        roomAt(mapEg, atEntrance, a, 0.1, 0.5);
        roomAt(mapEg, roomEg, c, 0.6, 0.2);
        roomAt(mapOg, roomOg, up2, 0.9, 0.3);
        entranceAt(mapEg, a, 0.1, 0.5);

        for (UUID target : new UUID[] {roomEg, roomOg}) {
            String route = mvc.perform(get("/api/routes?fromRoomId=" + atEntrance + "&toRoomId=" + target)
                            .with(actor(user)))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
            Object meters = JsonPath.read(route, "$.distanceMeters");
            Object seconds = JsonPath.read(route, "$.walkingSeconds");
            mvc.perform(get("/api/rooms/" + target + "/directions").with(actor(user)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.distanceMeters").value(meters))
                    .andExpect(jsonPath("$.walkingSeconds").value(seconds));
        }
    }
}
