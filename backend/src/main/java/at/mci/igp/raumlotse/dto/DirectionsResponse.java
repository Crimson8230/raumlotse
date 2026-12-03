package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.UUID;

/**
 * Directions from the entrance of the room's building to the room. When {@code available} is false there is a
 * {@code reason}, no distance or time and no steps.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DirectionsResponse(UUID roomId, boolean accessibleOnly, boolean available, String reason,
        Double distanceMeters, Integer walkingSeconds, List<DirectionStepResponse> steps) {
}
