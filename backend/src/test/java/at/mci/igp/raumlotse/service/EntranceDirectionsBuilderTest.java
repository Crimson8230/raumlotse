package at.mci.igp.raumlotse.service;

import static org.assertj.core.api.Assertions.assertThat;

import at.mci.igp.raumlotse.domain.ConnectionType;
import at.mci.igp.raumlotse.service.EntranceDirectionsBuilder.Side;
import at.mci.igp.raumlotse.service.EntranceDirectionsBuilder.Step;
import at.mci.igp.raumlotse.service.EntranceDirectionsBuilder.StepType;
import at.mci.igp.raumlotse.service.EntranceDirectionsBuilder.Turn;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Feature 028: path -> steps. Maps are 1000 x 1000 px, y grows downwards (north is smaller y). */
class EntranceDirectionsBuilderTest {

    UUID building = UUID.randomUUID();
    TestNetwork net = new TestNetwork();

    private List<Step> steps(UUID from, UUID to, String room, double roomX, double roomY) {
        RoutingGraph graph = RoutingGraph.build(net.network(), net.infos, false);
        var path = RouteCalculator.shortest(graph, from, to).orElseThrow();
        return EntranceDirectionsBuilder.build(graph, path, room, roomX, roomY);
    }

    @Test
    void straightCorridorWithIntermediateWaypointsIsOneWalkStep() {
        UUID m = net.addMap(building, "EG", 0, true);
        UUID a = net.wp(m, 0.1, 0.5);
        UUID b = net.wp(m, 0.3, 0.5);
        UUID c = net.wp(m, 0.5, 0.505); // < 30 degrees off: still straight
        net.seg(m, a, b, 10.0);
        net.seg(m, b, c, 10.0);

        List<Step> steps = steps(a, c, "A.101", 0.5, 0.6);

        assertThat(steps).hasSize(2);
        assertThat(steps.get(0).type()).isEqualTo(StepType.WALK);
        assertThat(steps.get(0).direction()).isEqualTo(Turn.STRAIGHT);
        assertThat(steps.get(0).meters()).isEqualTo(20.0);
        assertThat(steps.get(0).floorName()).isEqualTo("EG");
        assertThat(steps.get(1).type()).isEqualTo(StepType.ARRIVE);
        assertThat(steps.get(1).roomName()).isEqualTo("A.101");
    }

    @Test
    void turnsOfThirtyDegreesOrMoreAreLeftOrRight() {
        UUID m = net.addMap(building, "EG", 0, true);
        UUID a = net.wp(m, 0.1, 0.5);
        UUID b = net.wp(m, 0.5, 0.5);
        UUID north = net.wp(m, 0.5, 0.1);
        UUID south = net.wp(m, 0.5, 0.9);
        net.seg(m, a, b, 10.0);
        net.seg(m, b, north, 4.0);
        net.seg(m, b, south, 6.0);

        // facing east, north is on the left, south on the right (y grows downwards)
        List<Step> left = steps(a, north, "N", 0.5, 0.1);
        assertThat(left).extracting(Step::type).containsExactly(StepType.WALK, StepType.WALK, StepType.ARRIVE);
        assertThat(left.get(0).direction()).isEqualTo(Turn.STRAIGHT);
        assertThat(left.get(0).meters()).isEqualTo(10.0);
        assertThat(left.get(1).direction()).isEqualTo(Turn.LEFT);
        assertThat(left.get(1).meters()).isEqualTo(4.0);

        List<Step> right = steps(a, south, "S", 0.5, 0.9);
        assertThat(right.get(1).direction()).isEqualTo(Turn.RIGHT);
        assertThat(right.get(1).meters()).isEqualTo(6.0);
    }

    @Test
    void doorSideIsTheSideOfTheRoomMarkerRelativeToTheLastDirection() {
        UUID m = net.addMap(building, "EG", 0, true);
        UUID a = net.wp(m, 0.5, 0.9);
        UUID b = net.wp(m, 0.5, 0.5);
        net.seg(m, a, b, 8.0);

        // walking north: east is on the right, west on the left
        assertThat(steps(a, b, "R", 0.6, 0.5).get(1).doorSide()).isEqualTo(Side.RIGHT);
        assertThat(steps(a, b, "L", 0.4, 0.5).get(1).doorSide()).isEqualTo(Side.LEFT);
        // straight ahead or on the spot: not determinable
        assertThat(steps(a, b, "F", 0.5, 0.4).get(1).doorSide()).isNull();
        assertThat(steps(a, b, "O", 0.5, 0.5).get(1).doorSide()).isNull();
    }

    @Test
    void floorChangeIsItsOwnStepAndRestartsTheDirection() {
        UUID eg = net.addMap(building, "EG", 0, true);
        UUID og = net.addMap(building, "1. OG", 1, true);
        UUID a = net.wp(eg, 0.1, 0.5);
        UUID stairsEg = net.wp(eg, 0.5, 0.5);
        UUID stairsOg = net.wp(og, 0.5, 0.5);
        UUID room = net.wp(og, 0.5, 0.1); // turns left after the floor change
        net.seg(eg, a, stairsEg, 10.0);
        net.seg(og, stairsOg, room, 5.0);
        net.connection("Treppe Nord", ConnectionType.STAIRS, new UUID[] {eg, stairsEg}, new UUID[] {og, stairsOg});

        List<Step> steps = steps(a, room, "B.201", 0.6, 0.1);

        assertThat(steps).extracting(Step::type)
                .containsExactly(StepType.WALK, StepType.FLOOR_CHANGE, StepType.WALK, StepType.ARRIVE);
        Step change = steps.get(1);
        assertThat(change.connectionType()).isEqualTo(ConnectionType.STAIRS);
        assertThat(change.connectionName()).isEqualTo("Treppe Nord");
        assertThat(change.floorName()).isEqualTo("EG");
        assertThat(change.targetFloorName()).isEqualTo("1. OG");
        // the direction restarts on the new floor: first step straight, no turn relative to the old floor
        assertThat(steps.get(2).direction()).isEqualTo(Turn.STRAIGHT);
        assertThat(steps.get(2).floorName()).isEqualTo("1. OG");
        assertThat(steps.get(2).meters()).isEqualTo(5.0);
        assertThat(steps.get(3).floorName()).isEqualTo("1. OG");
    }

    @Test
    void roomAtTheEntranceWaypointIsOnlyArrive() {
        UUID m = net.addMap(building, "EG", 0, true);
        UUID a = net.wp(m, 0.1, 0.5);

        List<Step> steps = steps(a, a, "A.100", 0.1, 0.3);

        assertThat(steps).hasSize(1);
        assertThat(steps.get(0).type()).isEqualTo(StepType.ARRIVE);
        assertThat(steps.get(0).floorName()).isEqualTo("EG");
        assertThat(steps.get(0).doorSide()).isNull();
    }

    @Test
    void stepMetersAddUpToThePathMeters() {
        UUID m = net.addMap(building, "EG", 0, true);
        UUID a = net.wp(m, 0.1, 0.5);
        UUID b = net.wp(m, 0.5, 0.5);
        UUID c = net.wp(m, 0.5, 0.1);
        net.seg(m, a, b, 12.34);
        net.seg(m, b, c, 7.77);
        RoutingGraph graph = RoutingGraph.build(net.network(), net.infos, false);
        var path = RouteCalculator.shortest(graph, a, c).orElseThrow();

        double sum = EntranceDirectionsBuilder.build(graph, path, "X", 0.5, 0.1).stream()
                .filter(s -> s.type() == StepType.WALK).mapToDouble(Step::meters).sum();

        assertThat(sum).isEqualTo(20.1, org.assertj.core.data.Offset.offset(0.05));
    }
}
