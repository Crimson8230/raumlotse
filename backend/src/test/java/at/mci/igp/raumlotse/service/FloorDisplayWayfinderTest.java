package at.mci.igp.raumlotse.service;

import static org.assertj.core.api.Assertions.assertThat;

import at.mci.igp.raumlotse.service.FloorDisplayWayfinder.Direction;
import at.mci.igp.raumlotse.service.FloorDisplayWayfinder.Origin;
import at.mci.igp.raumlotse.service.FloorDisplayWayfinder.Reason;
import at.mci.igp.raumlotse.service.FloorDisplayWayfinder.Result;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Feature 027: walking directions from a floor display, eight sectors. Corridor at y = 0.5 on a 1000x1000 px map; the
 * display hangs north of its corridor point, so a person reading it looks north (up on the map).
 */
class FloorDisplayWayfinderTest {

    UUID building = UUID.randomUUID();
    TestNetwork net = new TestNetwork();
    UUID map;
    Map<UUID, FloorDisplayWayfinder.Marker> markers = new HashMap<>();

    @BeforeEach
    void setUp() {
        map = net.addMap(building, "EG", 0, true);
    }

    UUID point(double x, double y) {
        return net.wp(map, x, y);
    }

    UUID room(UUID waypoint, double markerX, double markerY) {
        UUID id = UUID.randomUUID();
        net.roomAt(id, map, waypoint);
        markers.put(id, new FloorDisplayWayfinder.Marker(markerX, markerY));
        return id;
    }

    Map<UUID, Result> calc(UUID waypoint, double displayX, double displayY) {
        return FloorDisplayWayfinder.calculate(RoutingGraph.build(net.network(), net.infos, false),
                new Origin(map, waypoint, displayX, displayY), markers);
    }

    // ---- sectors (pure geometry; map y points down, so "up" = north = facing direction in these cases)

    @ParameterizedTest
    @CsvSource({
            "0, -1, 0, -1, STRAIGHT", "0, -1, -1, -1, FRONT_LEFT", "0, -1, -1, 0, LEFT", "0, -1, -1, 1, BACK_LEFT",
            "0, -1, 0, 1, BEHIND", "0, -1, 1, 1, BACK_RIGHT", "0, -1, 1, 0, RIGHT", "0, -1, 1, -1, FRONT_RIGHT",
            // facing east: left is north
            "1, 0, 1, 0, STRAIGHT", "1, 0, 0, -1, LEFT", "1, 0, 0, 1, RIGHT", "1, 0, -1, 0, BEHIND",
            "1, 0, 1, -1, FRONT_LEFT", "1, 0, 1, 1, FRONT_RIGHT", "1, 0, -1, -1, BACK_LEFT", "1, 0, -1, 1, BACK_RIGHT"})
    void eightSectorsFollowTheFacingDirection(double fx, double fy, double sx, double sy, Direction expected) {
        assertThat(FloorDisplayWayfinder.sector(fx, fy, sx, sy)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"21, STRAIGHT", "24, FRONT_LEFT", "66, FRONT_LEFT", "69, LEFT", "111, LEFT", "114, BACK_LEFT",
            "156, BACK_LEFT", "159, BEHIND", "180, BEHIND", "-21, STRAIGHT", "-24, FRONT_RIGHT", "-69, RIGHT",
            "-114, BACK_RIGHT", "-159, BEHIND"})
    void sectorBordersAreAt22Point5Degrees(double degrees, Direction expected) {
        // facing north (0,-1); positive degrees turn to the left (west on a y-down map)
        double rad = Math.toRadians(degrees);
        double sx = -Math.sin(rad);
        double sy = -Math.cos(rad);
        assertThat(FloorDisplayWayfinder.sector(0, -1, sx, sy)).isEqualTo(expected);
    }

    // ---- routes

    @Test
    void roomsAlongTheCorridorGetDirectionMetersAndSeconds() {
        UUID here = point(0.5, 0.5);
        UUID west = point(0.2, 0.5);
        UUID east = point(0.8, 0.5);
        net.seg(map, west, here, 30);
        net.seg(map, here, east, 24);
        UUID w = room(west, 0.2, 0.4);
        UUID e = room(east, 0.8, 0.4);

        var result = calc(here, 0.5, 0.3);

        assertThat(result.get(w).route().direction()).isEqualTo(Direction.LEFT);
        assertThat(result.get(w).route().meters()).isEqualTo(30.0);
        assertThat(result.get(w).route().seconds()).isEqualTo(25);
        assertThat(result.get(e).route().direction()).isEqualTo(Direction.RIGHT);
        assertThat(result.get(e).route().meters()).isEqualTo(24.0);
        assertThat(result.get(e).route().seconds()).isEqualTo(20);
    }

    @Test
    void aRoomStraightAheadAndOneBehindTheViewer() {
        UUID here = point(0.5, 0.5);
        UUID ahead = point(0.5, 0.2);
        UUID behind = point(0.5, 0.8);
        net.seg(map, here, ahead, 12);
        net.seg(map, here, behind, 18);
        UUID a = room(ahead, 0.55, 0.15);
        UUID b = room(behind, 0.55, 0.85);

        var result = calc(here, 0.5, 0.3);

        assertThat(result.get(a).route().direction()).isEqualTo(Direction.STRAIGHT);
        assertThat(result.get(b).route().direction()).isEqualTo(Direction.BEHIND);
    }

    @Test
    void theDirectionFollowsTheFirstStepNotTheStraightLineToTheRoom() {
        UUID here = point(0.5, 0.5);
        UUID corner = point(0.7, 0.5);
        UUID far = point(0.7, 0.2);
        net.seg(map, here, corner, 20);
        net.seg(map, corner, far, 30);
        UUID r = room(far, 0.75, 0.2);

        var result = calc(here, 0.5, 0.3);

        // first step goes east = right, although the room lies north-east
        assertThat(result.get(r).route().direction()).isEqualTo(Direction.RIGHT);
        assertThat(result.get(r).route().meters()).isEqualTo(50.0);
    }

    @Test
    void aRoomAtTheViewersOwnWaypointIsZeroMetersAwayAndDirectionComesFromItsMarker() {
        UUID here = point(0.5, 0.5);
        UUID side = room(here, 0.3, 0.5);

        var result = calc(here, 0.5, 0.3);

        assertThat(result.get(side).route().meters()).isZero();
        assertThat(result.get(side).route().seconds()).isZero();
        assertThat(result.get(side).route().direction()).isEqualTo(Direction.LEFT);
    }

    @Test
    void unusableCasesGiveAReasonInsteadOfAnInventedRoute() {
        UUID here = point(0.5, 0.5);
        UUID near = point(0.6, 0.5);
        UUID island = point(0.9, 0.9);
        net.seg(map, here, near, 10);
        UUID attached = room(near, 0.6, 0.4);
        UUID separate = room(island, 0.9, 0.8);
        UUID unattached = UUID.randomUUID();
        markers.put(unattached, new FloorDisplayWayfinder.Marker(0.1, 0.1));

        var result = calc(here, 0.5, 0.3);

        assertThat(result.get(attached).route()).isNotNull();
        assertThat(result.get(separate).reason()).isEqualTo(Reason.UNREACHABLE);
        assertThat(result.get(unattached).reason()).isEqualTo(Reason.ROOM_NOT_ATTACHED);
    }

    @Test
    void aDisplayOnItsOwnAttachmentPointHasNoOrientation() {
        UUID here = point(0.5, 0.5);
        UUID near = point(0.6, 0.5);
        net.seg(map, here, near, 10);
        UUID r = room(near, 0.6, 0.4);

        var result = calc(here, 0.5, 0.5);

        assertThat(result.get(r).reason()).isEqualTo(Reason.NO_ORIENTATION);
        assertThat(result.get(r).route()).isNull();
    }

    @Test
    void aMapWithoutScaleGivesScaleMissing() {
        UUID noScale = net.addMap(building, "OG", 1, false);
        UUID here = net.wp(noScale, 0.5, 0.5);
        UUID near = net.wp(noScale, 0.6, 0.5);
        UUID room = UUID.randomUUID();
        net.roomAt(room, noScale, near);
        markers.put(room, new FloorDisplayWayfinder.Marker(0.6, 0.4));

        var result = FloorDisplayWayfinder.calculate(RoutingGraph.build(net.network(), net.infos, false),
                new Origin(noScale, here, 0.5, 0.3), markers);

        assertThat(result.get(room).reason()).isEqualTo(Reason.SCALE_MISSING);
    }

    @Test
    void roomsAttachedOnAnotherMapAreNotRoutedAcrossFloors() {
        UUID og = net.addMap(building, "OG", 1, true);
        UUID here = point(0.5, 0.5);
        UUID upstairs = net.wp(og, 0.5, 0.5);
        UUID room = UUID.randomUUID();
        net.roomAt(room, og, upstairs);
        markers.put(room, new FloorDisplayWayfinder.Marker(0.5, 0.4));

        var result = calc(here, 0.5, 0.3);

        assertThat(result.get(room).reason()).isEqualTo(Reason.ROOM_NOT_ATTACHED);
    }
}
