package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** One step of the directions; fields that do not apply to the step type are omitted. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DirectionStepResponse(String type, String floorName, String direction, Double meters,
        String connectionType, String connectionName, String targetFloorName, String roomName, String doorSide) {
}
