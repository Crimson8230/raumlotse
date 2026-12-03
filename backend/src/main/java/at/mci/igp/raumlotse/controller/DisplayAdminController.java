package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.dto.AuthenticatedUser;
import at.mci.igp.raumlotse.dto.DisplayTokenResponse;
import at.mci.igp.raumlotse.repository.RoomRepository;
import at.mci.igp.raumlotse.service.DisplayTokenService;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Administration of display tokens and devices (feature 026). Under /api/admin: administrators only. */
@RestController
public class DisplayAdminController {

    private static final Logger log = LoggerFactory.getLogger(DisplayAdminController.class);

    private final DisplayTokenService tokens;
    private final RoomRepository rooms;

    public DisplayAdminController(DisplayTokenService tokens, RoomRepository rooms) {
        this.tokens = tokens;
        this.rooms = rooms;
    }

    private void requireRoom(UUID roomId) {
        if (!rooms.existsById(roomId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Raum nicht gefunden.");
        }
    }

    static UUID userId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Anmeldung erforderlich.");
        }
        return user.userId();
    }

    @GetMapping("/api/admin/rooms/{roomId}/display-token")
    public DisplayTokenResponse status(@PathVariable UUID roomId) {
        requireRoom(roomId);
        return tokens.status(roomId)
                .map(t -> new DisplayTokenResponse(true, t.getCreatedAt(), t.getLastUsedAt(), null))
                .orElseGet(DisplayTokenResponse::inactive);
    }

    /** Creates the room's token or replaces the active one; the secret is part of this response only. */
    @PutMapping("/api/admin/rooms/{roomId}/display-token")
    public DisplayTokenResponse createOrRotate(@PathVariable UUID roomId, Authentication authentication) {
        requireRoom(roomId);
        var created = tokens.createOrRotate(roomId, userId(authentication));
        log.info("Display token created or rotated for room {}", roomId);
        return new DisplayTokenResponse(true, created.token().getCreatedAt(), null, created.secret());
    }

    @DeleteMapping("/api/admin/rooms/{roomId}/display-token")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable UUID roomId) {
        requireRoom(roomId);
        tokens.revoke(roomId);
        log.info("Display token revoked for room {}", roomId);
    }
}
