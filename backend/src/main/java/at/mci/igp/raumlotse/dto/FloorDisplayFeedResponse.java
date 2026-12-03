package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-only feed of one floor (feature 027). Only room names, event titles and times, status and walking directions:
 * there is deliberately no field for people, notes or equipment, so none can leak.
 */
public record FloorDisplayFeedResponse(String buildingName, String floorName, Instant generatedAt, DisplayInfo display,
        List<RoomEntry> rooms) {

    public record DisplayInfo(String name, String pathStatus) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RoomEntry(UUID roomId, String name, String status, EventSlot current, EventSlot next, Route route,
            String routeReason) {
    }

    /** {@code title} is null when the reservation has no public event title; it is always part of the JSON. */
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public record EventSlot(String title, Instant start, Instant end) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Route(String direction, double meters, int seconds) {
    }
}
