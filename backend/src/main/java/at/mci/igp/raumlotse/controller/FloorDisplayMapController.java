package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.dto.AttachmentRequest;
import at.mci.igp.raumlotse.dto.DisplayPositionRequest;
import at.mci.igp.raumlotse.dto.MapFloorDisplaysResponse;
import at.mci.igp.raumlotse.service.FloorDisplayService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Floor displays on the map: read for all signed-in users, placement and attachment for map maintainers (feature 027). */
@RestController
public class FloorDisplayMapController {

    private final FloorDisplayService service;

    public FloorDisplayMapController(FloorDisplayService service) {
        this.service = service;
    }

    @GetMapping("/api/maps/{mapId}/floor-displays")
    public MapFloorDisplaysResponse list(@PathVariable UUID mapId) {
        return service.onMap(mapId);
    }

    @PutMapping("/api/maps/{mapId}/floor-displays/{displayId}/placement")
    public ResponseEntity<Void> place(@PathVariable UUID mapId, @PathVariable UUID displayId,
            @RequestBody DisplayPositionRequest position) {
        var result = service.place(mapId, displayId, position.x(), position.y());
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).build();
    }

    @DeleteMapping("/api/maps/{mapId}/floor-displays/{displayId}/placement")
    public ResponseEntity<Void> removePlacement(@PathVariable UUID mapId, @PathVariable UUID displayId) {
        service.removePlacement(mapId, displayId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/api/maps/{mapId}/floor-displays/{displayId}/path-attachment")
    public ResponseEntity<Void> attach(@PathVariable UUID mapId, @PathVariable UUID displayId,
            @Valid @RequestBody AttachmentRequest request) {
        var result = service.attach(mapId, displayId, request.waypointId());
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).build();
    }

    @DeleteMapping("/api/maps/{mapId}/floor-displays/{displayId}/path-attachment")
    public ResponseEntity<Void> removeAttachment(@PathVariable UUID mapId, @PathVariable UUID displayId) {
        service.removeAttachment(mapId, displayId);
        return ResponseEntity.noContent().build();
    }
}
