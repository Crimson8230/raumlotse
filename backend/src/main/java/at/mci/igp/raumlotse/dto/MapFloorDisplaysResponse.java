package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.UUID;

/** Floor displays of one map: placed ones with position, and the not yet placed displays of the map's floor. */
public record MapFloorDisplaysResponse(List<Placed> placed, List<Unplaced> unplaced) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Placed(UUID id, String name, double x, double y, UUID waypointId, String pathStatus) {
    }

    public record Unplaced(UUID id, String name) {
    }
}
