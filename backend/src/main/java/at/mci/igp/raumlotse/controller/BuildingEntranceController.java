package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.dto.AttachmentRequest;
import at.mci.igp.raumlotse.dto.EntrancePositionRequest;
import at.mci.igp.raumlotse.dto.EntranceResponse;
import at.mci.igp.raumlotse.service.BuildingEntranceService;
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

/** The building entrance on the map: read for all signed-in users, changes for map maintainers (feature 028). */
@RestController
public class BuildingEntranceController {

    private final BuildingEntranceService service;

    public BuildingEntranceController(BuildingEntranceService service) {
        this.service = service;
    }

    @GetMapping("/api/maps/{mapId}/entrance")
    public ResponseEntity<EntranceResponse> get(@PathVariable UUID mapId) {
        return service.onMap(mapId).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/api/maps/{mapId}/entrance")
    public ResponseEntity<EntranceResponse> set(@PathVariable UUID mapId,
            @RequestBody EntrancePositionRequest position) {
        var saved = service.set(mapId, position.x(), position.y());
        return ResponseEntity.status(saved.created() ? HttpStatus.CREATED : HttpStatus.OK).body(saved.entrance());
    }

    @DeleteMapping("/api/maps/{mapId}/entrance")
    public ResponseEntity<Void> remove(@PathVariable UUID mapId) {
        service.remove(mapId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/api/maps/{mapId}/entrance/path-attachment")
    public EntranceResponse attach(@PathVariable UUID mapId, @Valid @RequestBody AttachmentRequest request) {
        return service.attach(mapId, request.waypointId());
    }

    @DeleteMapping("/api/maps/{mapId}/entrance/path-attachment")
    public ResponseEntity<Void> detach(@PathVariable UUID mapId) {
        service.detach(mapId);
        return ResponseEntity.noContent().build();
    }
}
