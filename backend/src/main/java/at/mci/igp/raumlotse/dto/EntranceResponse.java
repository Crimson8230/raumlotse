package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.UUID;

/** The entrance of a building as placed on a map; {@code attached} tells whether it is linked to the path network. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EntranceResponse(UUID id, UUID buildingId, UUID mapId, double x, double y, UUID waypointId,
        boolean attached) {
}
