package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.ConnectionType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Turns a shortest path into walking steps (feature 028); pure logic without data access.
 *
 * <p>Consecutive edges that continue within {@link #STRAIGHT_LIMIT_DEGREES} of the previous direction form one walk
 * step. Bigger bends start a new step labeled left or right (the map's y axis points down, so a negative cross product
 * is a left turn). A floor change is its own step, after which the direction starts anew. The last step names the room
 * and, if the room marker clearly lies to one side of the last direction, the door side.
 */
public final class EntranceDirectionsBuilder {

    public enum StepType { WALK, FLOOR_CHANGE, ARRIVE }

    public enum Turn { STRAIGHT, LEFT, RIGHT }

    public enum Side { LEFT, RIGHT }

    /** Fields that do not apply to the step type are null. */
    public record Step(StepType type, String floorName, Turn direction, Double meters, ConnectionType connectionType,
            String connectionName, String targetFloorName, String roomName, Side doorSide) {
    }

    static final double STRAIGHT_LIMIT_DEGREES = 30.0;

    /** The room marker counts as left/right only when it deviates at least this much from the last direction. */
    private static final double DOOR_SIDE_MIN_SINE = Math.sin(Math.toRadians(30.0));

    private EntranceDirectionsBuilder() {
    }

    /**
     * @param roomX roomY marker of the room on its map, as fractions (0..1)
     */
    public static List<Step> build(RoutingGraph graph, RouteCalculator.Path path, String roomName, double roomX,
            double roomY) {
        List<Step> steps = new ArrayList<>();
        double[] heading = null; // direction of the last walking edge on the current floor, in pixels
        Turn legTurn = Turn.STRAIGHT;
        double legMeters = 0.0;
        String legFloor = null;
        boolean legOpen = false;

        for (int i = 1; i < path.nodes().size(); i++) {
            RoutingGraph.Node from = graph.node(path.nodes().get(i - 1));
            RoutingGraph.Node to = graph.node(path.nodes().get(i));
            RoutingGraph.Edge edge = path.edges().get(i - 1);
            if (edge.connection() != null) {
                if (legOpen) {
                    steps.add(walk(legFloor, legTurn, legMeters));
                    legOpen = false;
                }
                steps.add(new Step(StepType.FLOOR_CHANGE, graph.mapInfo(from.mapId()).floorName(), null, null,
                        edge.connection().type(), edge.connection().name(), graph.mapInfo(to.mapId()).floorName(), null,
                        null));
                heading = null;
                continue;
            }
            double[] vector = vector(graph, from, to);
            if (length(vector) == 0.0) {
                legMeters += edge.meters();
                continue;
            }
            if (!legOpen) {
                legOpen = true;
                legTurn = turn(heading, vector);
                legMeters = 0.0;
                legFloor = graph.mapInfo(from.mapId()).floorName();
            } else {
                Turn bend = turn(heading, vector);
                if (bend != Turn.STRAIGHT) {
                    steps.add(walk(legFloor, legTurn, legMeters));
                    legTurn = bend;
                    legMeters = 0.0;
                }
            }
            legMeters += edge.meters();
            heading = vector;
        }
        if (legOpen) {
            steps.add(walk(legFloor, legTurn, legMeters));
        }

        RoutingGraph.Node last = graph.node(path.nodes().get(path.nodes().size() - 1));
        steps.add(new Step(StepType.ARRIVE, graph.mapInfo(last.mapId()).floorName(), null, null, null, null, null,
                roomName, doorSide(graph, last, heading, roomX, roomY)));
        return List.copyOf(steps);
    }

    private static Step walk(String floorName, Turn direction, double meters) {
        return new Step(StepType.WALK, floorName, direction, Math.round(meters * 10.0) / 10.0, null, null, null, null,
                null);
    }

    private static double[] vector(RoutingGraph graph, RoutingGraph.Node from, RoutingGraph.Node to) {
        return new double[] {(to.x() - from.x()) * graph.widthPx(to.mapId()),
                (to.y() - from.y()) * graph.heightPx(to.mapId())};
    }

    private static double length(double[] v) {
        return Math.hypot(v[0], v[1]);
    }

    private static double cross(double[] a, double[] b) {
        return a[0] * b[1] - a[1] * b[0];
    }

    /** Direction of {@code next} relative to {@code previous}; without a previous direction it is straight. */
    private static Turn turn(double[] previous, double[] next) {
        if (previous == null) {
            return Turn.STRAIGHT;
        }
        double cross = cross(previous, next);
        double dot = previous[0] * next[0] + previous[1] * next[1];
        double angle = Math.toDegrees(Math.atan2(Math.abs(cross), dot));
        if (angle < STRAIGHT_LIMIT_DEGREES) {
            return Turn.STRAIGHT;
        }
        return cross < 0 ? Turn.LEFT : Turn.RIGHT;
    }

    private static Side doorSide(RoutingGraph graph, RoutingGraph.Node last, double[] heading, double roomX,
            double roomY) {
        if (heading == null) {
            return null;
        }
        double[] toRoom = {(roomX - last.x()) * graph.widthPx(last.mapId()),
                (roomY - last.y()) * graph.heightPx(last.mapId())};
        double distance = length(toRoom);
        if (distance == 0.0) {
            return null;
        }
        double sine = cross(heading, toRoom) / (length(heading) * distance);
        if (Math.abs(sine) < DOOR_SIDE_MIN_SINE) {
            return null;
        }
        return sine < 0 ? Side.LEFT : Side.RIGHT;
    }
}
