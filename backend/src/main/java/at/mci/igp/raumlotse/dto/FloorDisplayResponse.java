package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

/** A floor display with token and path status for administrators (feature 027). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FloorDisplayResponse(UUID id, UUID floorId, String buildingName, String floorName, String name,
        UUID mapId, String pathStatus, FloorDisplayTokenResponse token) {
}
