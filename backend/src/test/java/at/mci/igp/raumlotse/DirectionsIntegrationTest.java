package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Directions from the entrance to a room (feature 028). Maps are 200 x 100 px, 20 m wide: 1 x unit = 20 m, 1 y unit =
 * 10 m. EG: entrance A (0.1|0.5) -> B (0.6|0.5), 10 m east; C (0.6|0.1) 4 m north of B (room EG, door on the east);
 * E (0.8|0.5) 4 m east of B. 1. OG: stairs top at (0.6|0.5), lift top at (0.8|0.5), room OG at (0.9|0.5).
 */
class DirectionsIntegrationTest extends EntranceIntegrationSupport {

    UUID wpA;
    UUID wpB;
    UUID wpC;
    UUID wpE;

    @BeforeEach
    void network() throws Exception {
        wpA = waypoint(mapEg, 0.1, 0.5);
        wpB = waypoint(mapEg, 0.6, 0.5);
        wpC = waypoint(mapEg, 0.6, 0.1);
        wpE = waypoint(mapEg, 0.8, 0.5);
        segment(mapEg, wpA, wpB);
        segment(mapEg, wpB, wpC);
        segment(mapEg, wpB, wpE);
        UUID upStairs = waypoint(mapOg, 0.6, 0.5);
        UUID upLift = waypoint(mapOg, 0.8, 0.5);
        UUID upRoom = waypoint(mapOg, 0.9, 0.5);
        segment(mapOg, upStairs, upLift);
        segment(mapOg, upLift, upRoom);
        UUID stairs = connection("Treppe A", "STAIRS");
        UUID lift = connection("Aufzug 1", "ELEVATOR");
        attachPoint(mapEg, connectionPoint(stairs, mapEg, 0.6, 0.5), wpB);
        attachPoint(mapOg, connectionPoint(stairs, mapOg, 0.6, 0.5), upStairs);
        attachPoint(mapEg, connectionPoint(lift, mapEg, 0.8, 0.5), wpE);
        attachPoint(mapOg, connectionPoint(lift, mapOg, 0.8, 0.5), upLift);
        place(mapEg, roomEg, 0.7, 0.1); // east of C
        attach(mapEg, roomEg, wpC);
        roomAt(mapOg, roomOg, upRoom, 0.9, 0.5); // marker 0.2 north of the waypoint
        entranceAt(mapEg, wpA, 0.1, 0.5);
    }

    ResultActions directions(UUID room, boolean accessibleOnly) throws Exception {
        return mvc.perform(get("/api/rooms/" + room + "/directions?accessibleOnly=" + accessibleOnly)
                .with(actor(user)));
    }

    @Test
    void sameFloorWalksEastThenLeftAndTheDoorIsOnTheRight() throws Exception {
        directions(roomEg, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.reason").doesNotExist())
                .andExpect(jsonPath("$.distanceMeters").value(14.0))
                .andExpect(jsonPath("$.walkingSeconds").value(12))
                .andExpect(jsonPath("$.steps.length()").value(3))
                .andExpect(jsonPath("$.steps[0].type").value("WALK"))
                .andExpect(jsonPath("$.steps[0].direction").value("STRAIGHT"))
                .andExpect(jsonPath("$.steps[0].meters").value(10.0))
                .andExpect(jsonPath("$.steps[0].floorName").value("EG"))
                .andExpect(jsonPath("$.steps[1].direction").value("LEFT"))
                .andExpect(jsonPath("$.steps[1].meters").value(4.0))
                .andExpect(jsonPath("$.steps[2].type").value("ARRIVE"))
                .andExpect(jsonPath("$.steps[2].roomName").value("R-EG"))
                .andExpect(jsonPath("$.steps[2].doorSide").value("RIGHT"));
    }

    @Test
    void otherFloorUsesTheStairsByDefault() throws Exception {
        directions(roomOg, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.distanceMeters").value(16.0))
                .andExpect(jsonPath("$.walkingSeconds").value(28))
                .andExpect(jsonPath("$.steps.length()").value(4))
                .andExpect(jsonPath("$.steps[0].meters").value(10.0))
                .andExpect(jsonPath("$.steps[1].type").value("FLOOR_CHANGE"))
                .andExpect(jsonPath("$.steps[1].connectionType").value("STAIRS"))
                .andExpect(jsonPath("$.steps[1].connectionName").value("Treppe A"))
                .andExpect(jsonPath("$.steps[1].floorName").value("EG"))
                .andExpect(jsonPath("$.steps[1].targetFloorName").value("1. OG"))
                .andExpect(jsonPath("$.steps[2].floorName").value("1. OG"))
                .andExpect(jsonPath("$.steps[2].direction").value("STRAIGHT"))
                .andExpect(jsonPath("$.steps[2].meters").value(6.0))
                .andExpect(jsonPath("$.steps[3].type").value("ARRIVE"))
                .andExpect(jsonPath("$.steps[3].doorSide").value("LEFT"));
    }

    @Test
    void accessibleOnlyUsesTheElevator() throws Exception {
        directions(roomOg, true).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.accessibleOnly").value(true))
                .andExpect(jsonPath("$.distanceMeters").value(16.0))
                .andExpect(jsonPath("$.walkingSeconds").value(43))
                .andExpect(jsonPath("$.steps[0].meters").value(14.0))
                .andExpect(jsonPath("$.steps[1].connectionType").value("ELEVATOR"))
                .andExpect(jsonPath("$.steps[1].connectionName").value("Aufzug 1"))
                .andExpect(jsonPath("$.steps[2].meters").value(2.0));
        // a room on the entrance floor does not need a lift
        directions(roomEg, true).andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.distanceMeters").value(14.0));
    }

    @Test
    void withoutAnElevatorTheAccessibleVariantReportsNoAccessibleRoute() throws Exception {
        db.update("delete from connection_point where connection_id in (select id from connection where type = 'ELEVATOR')");
        db.update("delete from connection where type = 'ELEVATOR'");
        directions(roomOg, true).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value("NO_ACCESSIBLE_ROUTE"))
                .andExpect(jsonPath("$.steps.length()").value(0))
                .andExpect(jsonPath("$.distanceMeters").doesNotExist())
                .andExpect(jsonPath("$.walkingSeconds").doesNotExist());
        directions(roomOg, false).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void roomAtTheEntranceWaypointIsOnlyArrive() throws Exception {
        UUID atEntrance = room("Am Eingang", floorEg);
        roomAt(mapEg, atEntrance, wpA, 0.1, 0.5);
        directions(atEntrance, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.distanceMeters").value(0.0))
                .andExpect(jsonPath("$.steps.length()").value(1))
                .andExpect(jsonPath("$.steps[0].type").value("ARRIVE"));
    }

    @Test
    void noEntranceInTheBuilding() throws Exception {
        db.update("delete from building_entrance");
        assertUnavailable(roomEg, "NO_ENTRANCE");
    }

    @Test
    void entranceOfAnotherBuildingIsNeverUsed() throws Exception {
        db.update("delete from building_entrance");
        UUID other = UUID.randomUUID();
        UUID otherFloor = UUID.randomUUID();
        UUID otherMap = UUID.randomUUID();
        db.update("insert into building(id,name) values (?,?)", other, "Haus B");
        db.update("insert into floor(id,building_id,name) values (?,?,?)", otherFloor, other, "EG");
        db.update("insert into floor_map(id,floor_id,content_type,width_px,height_px) values (?,?,'image/png',200,100)",
                otherMap, otherFloor);
        db.update("insert into building_entrance(id,building_id,map_id,x,y,created_at) values (?,?,?,0.1,0.5,now())",
                UUID.randomUUID(), other, otherMap);
        assertUnavailable(roomEg, "NO_ENTRANCE");
    }

    @Test
    void entranceThatIsNoLongerOnTheGroundFloorCountsAsMissing() throws Exception {
        db.update("update floor set position = 1, ground_floor = false where id = ?", floorEg);
        db.update("update floor set position = 0, ground_floor = true where id = ?", floorOg);
        assertUnavailable(roomEg, "NO_ENTRANCE");
    }

    @Test
    void entranceNotAttached() throws Exception {
        db.update("update building_entrance set waypoint_id = null");
        assertUnavailable(roomEg, "ENTRANCE_NOT_ATTACHED");
    }

    @Test
    void roomNotAttached() throws Exception {
        UUID unattached = room("Lose", floorEg);
        assertUnavailable(unattached, "ROOM_NOT_ATTACHED");
        place(mapEg, unattached, 0.3, 0.3); // placed but still not attached
        assertUnavailable(unattached, "ROOM_NOT_ATTACHED");
    }

    @Test
    void scaleMissing() throws Exception {
        db.update("delete from map_reference_segment where map_id = ?", mapEg);
        assertUnavailable(roomEg, "SCALE_MISSING");
    }

    @Test
    void notConnected() throws Exception {
        UUID island = waypoint(mapEg, 0.9, 0.9);
        UUID lonely = room("Insel", floorEg);
        roomAt(mapEg, lonely, island, 0.9, 0.9);
        assertUnavailable(lonely, "NOT_CONNECTED");
    }

    @Test
    void unknownRoomAndAnonymousCaller() throws Exception {
        mvc.perform(get("/api/rooms/" + UUID.randomUUID() + "/directions").with(actor(user)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/rooms/" + roomEg + "/directions")).andExpect(status().isUnauthorized());
    }

    @Test
    void changesAreVisibleOnTheNextRequest() throws Exception {
        directions(roomEg, false).andExpect(jsonPath("$.available").value(true));
        db.update("delete from building_entrance");
        directions(roomEg, false).andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value("NO_ENTRANCE"));
        entranceAt(mapEg, wpB, 0.6, 0.5);
        directions(roomEg, false).andExpect(jsonPath("$.distanceMeters").value(4.0));
    }

    @Test
    void requestsDoNotChangeAnyMapData() throws Exception {
        var before = snapshotMapTables();
        directions(roomOg, false).andExpect(status().isOk());
        directions(roomEg, true).andExpect(status().isOk());
        assertThat(snapshotMapTables()).isEqualTo(before);
    }

    private void assertUnavailable(UUID room, String reason) throws Exception {
        directions(room, false).andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.reason").value(reason))
                .andExpect(jsonPath("$.steps.length()").value(0))
                .andExpect(jsonPath("$.distanceMeters").doesNotExist())
                .andExpect(jsonPath("$.walkingSeconds").doesNotExist());
    }
}
