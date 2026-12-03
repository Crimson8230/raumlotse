package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.dto.FloorDisplayRequest;
import at.mci.igp.raumlotse.dto.FloorDisplayResponse;
import at.mci.igp.raumlotse.dto.FloorDisplayTokenResponse;
import at.mci.igp.raumlotse.service.FloorDisplayService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Administration of floor displays and their tokens (feature 027). Under /api/admin: administrators only. */
@RestController
public class FloorDisplayAdminController {

    private final FloorDisplayService service;

    public FloorDisplayAdminController(FloorDisplayService service) {
        this.service = service;
    }

    @GetMapping("/api/admin/floors/{floorId}/displays")
    public List<FloorDisplayResponse> list(@PathVariable UUID floorId) {
        return service.list(floorId);
    }

    @PostMapping("/api/admin/floors/{floorId}/displays")
    public ResponseEntity<FloorDisplayResponse> create(@PathVariable UUID floorId, @RequestBody FloorDisplayRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(floorId, request.name()));
    }

    @PutMapping("/api/admin/floor-displays/{displayId}")
    public FloorDisplayResponse rename(@PathVariable UUID displayId, @RequestBody FloorDisplayRequest request) {
        return service.rename(displayId, request.name());
    }

    @DeleteMapping("/api/admin/floor-displays/{displayId}")
    public ResponseEntity<Void> delete(@PathVariable UUID displayId) {
        service.delete(displayId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/admin/floor-displays/{displayId}/token")
    public FloorDisplayTokenResponse tokenStatus(@PathVariable UUID displayId) {
        return service.tokenStatus(displayId);
    }

    /** Creates the display's token or replaces the active one; the secret is part of this response only. */
    @PutMapping("/api/admin/floor-displays/{displayId}/token")
    public FloorDisplayTokenResponse createOrRotate(@PathVariable UUID displayId, Authentication authentication) {
        return service.createOrRotateToken(displayId, DisplayAdminController.userId(authentication));
    }

    @DeleteMapping("/api/admin/floor-displays/{displayId}/token")
    public ResponseEntity<Void> revoke(@PathVariable UUID displayId) {
        service.revokeToken(displayId);
        return ResponseEntity.noContent().build();
    }
}
