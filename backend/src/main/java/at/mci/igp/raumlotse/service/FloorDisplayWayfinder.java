package at.mci.igp.raumlotse.service;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Walking directions from a floor display to the rooms of its floor (feature 027). Uses the routing building blocks of
 * feature 024 (graph, shortest-path tree, walking speed, rounding), so meters and seconds are identical to the route
 * and neighbor results. New is only the direction: eight sectors instead of left/right/straight.
 *
 * <p>The person reading the display stands at the display's attachment waypoint and looks at the display marker; that
 * is "straight ahead". The direction of a room is the side and angle of the first step of its shortest route.
 */
public final class FloorDisplayWayfinder {

    public enum Direction { STRAIGHT, FRONT_RIGHT, RIGHT, BACK_RIGHT, BEHIND, BACK_LEFT, LEFT, FRONT_LEFT }

    public enum Reason { ROOM_NOT_ATTACHED, UNREACHABLE, SCALE_MISSING, NO_ORIENTATION }

    /** Marker position of a room on the display's map, as fractions (0..1). */
    public record Marker(double x, double y) {
    }

    /** Where the viewer stands (waypoint on {@code mapId}) and where the display marker is (fractions of the map). */
    public record Origin(UUID mapId, UUID waypointId, double displayX, double displayY) {
    }

    public record Route(Direction direction, double meters, int seconds) {
    }

    /** Either a route or the reason why none can be given. */
    public record Result(Route route, Reason reason) {
        static Result of(Route route) {
            return new Result(route, null);
        }

        static Result failure(Reason reason) {
            return new Result(null, reason);
        }
    }

    private FloorDisplayWayfinder() {
    }

    /**
     * @param rooms every room of the floor with its marker on the display's map ({@code null} when not placed)
     * @return one result per given room
     */
    public static Map<UUID, Result> calculate(RoutingGraph graph, Origin origin, Map<UUID, Marker> rooms) {
        Map<UUID, Result> results = new HashMap<>();
        UUID mapId = origin.mapId();
        if (!graph.scaleAvailable(mapId)) {
            rooms.keySet().forEach(id -> results.put(id, Result.failure(Reason.SCALE_MISSING)));
            return results;
        }
        RoutingGraph.Node start = graph.node(origin.waypointId());
        double width = graph.widthPx(mapId);
        double height = graph.heightPx(mapId);
        // Facing direction: from the corridor point to the display.
        double fx = (origin.displayX() - start.x()) * width;
        double fy = (origin.displayY() - start.y()) * height;
        if (Math.hypot(fx, fy) < PathGeometry.COINCIDENCE_EPSILON * Math.min(width, height)) {
            rooms.keySet().forEach(id -> results.put(id, Result.failure(Reason.NO_ORIENTATION)));
            return results;
        }

        RouteCalculator.Tree tree = RouteCalculator.tree(graph, origin.waypointId(), mapId);
        for (Map.Entry<UUID, Marker> room : rooms.entrySet()) {
            UUID roomId = room.getKey();
            UUID waypoint = graph.roomWaypoint(roomId).orElse(null);
            if (waypoint == null || !mapId.equals(graph.roomMap(roomId).orElse(null))) {
                results.put(roomId, Result.failure(Reason.ROOM_NOT_ATTACHED));
                continue;
            }
            if (!tree.reachable(waypoint)) {
                results.put(roomId, Result.failure(Reason.UNREACHABLE));
                continue;
            }
            double sx;
            double sy;
            UUID hop = tree.firstHop(waypoint);
            if (hop == null) {
                // The room is entered at the viewer's own waypoint: use the side its marker lies on.
                Marker marker = room.getValue();
                sx = marker == null ? 0 : (marker.x() - start.x()) * width;
                sy = marker == null ? 0 : (marker.y() - start.y()) * height;
            } else {
                RoutingGraph.Node node = graph.node(hop);
                sx = (node.x() - start.x()) * width;
                sy = (node.y() - start.y()) * height;
            }
            double meters = tree.meters(waypoint);
            Direction direction = Math.hypot(sx, sy) == 0 ? Direction.STRAIGHT : sector(fx, fy, sx, sy);
            results.put(roomId, Result.of(new Route(direction, round1(meters),
                    (int) Math.round(meters / RoutingDefaults.WALKING_SPEED_MPS))));
        }
        return results;
    }

    /**
     * Eight 45° sectors around the facing vector (fx, fy); positive angles turn left. Map y points down, so the left
     * of a person facing (fx, fy) is (fy, -fx). Sector borders lie at 22.5°, 67.5°, 112.5° and 157.5°.
     */
    static Direction sector(double fx, double fy, double sx, double sy) {
        double dot = fx * sx + fy * sy;
        double left = sx * fy + sy * -fx;
        double angle = Math.toDegrees(Math.atan2(left, dot));
        int index = (int) Math.round(angle / 45.0);
        return switch (index) {
            case 0 -> Direction.STRAIGHT;
            case 1 -> Direction.FRONT_LEFT;
            case 2 -> Direction.LEFT;
            case 3 -> Direction.BACK_LEFT;
            case -1 -> Direction.FRONT_RIGHT;
            case -2 -> Direction.RIGHT;
            case -3 -> Direction.BACK_RIGHT;
            default -> Direction.BEHIND;
        };
    }

    private static double round1(double meters) {
        return Math.round(meters * 10.0) / 10.0;
    }
}
