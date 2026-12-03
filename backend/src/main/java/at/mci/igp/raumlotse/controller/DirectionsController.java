package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.dto.DirectionsResponse;
import at.mci.igp.raumlotse.service.DirectionsService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Read-only walking directions from the building entrance to a room (feature 028); nothing here changes data. */
@RestController
public class DirectionsController {

    private final DirectionsService directions;

    public DirectionsController(DirectionsService directions) {
        this.directions = directions;
    }

    @GetMapping("/api/rooms/{roomId}/directions")
    public DirectionsResponse directions(@PathVariable UUID roomId,
            @RequestParam(defaultValue = "false") boolean accessibleOnly) {
        return directions.directions(roomId, accessibleOnly);
    }
}
