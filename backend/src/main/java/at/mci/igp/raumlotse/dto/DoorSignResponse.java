package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read model of the door sign of exactly one room (feature 026). Titles only: no person, note, attendee count or
 * device data, and no clock, so that the rendered image changes only when the content changes.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DoorSignResponse(String house, String floor, RoomRef room, Event current, Next next, List<Busy> day,
        Neighbors neighbors, String checkInUrl, Instant nextChangeAt) {

    public record RoomRef(UUID id, String name) {}

    public record Event(String title, Instant start, Instant end) {}

    public record Next(String title, Instant start) {}

    /** A busy period of the day strip (08:00 to 20:00 local time), clipped to the visible hours. */
    public record Busy(Instant start, Instant end) {}

    /** {@code status} is AVAILABLE, RESERVED or OCCUPIED. */
    public record Neighbor(String name, String status, String eventTitle) {}

    public record Neighbors(Neighbor left, Neighbor right) {}
}
