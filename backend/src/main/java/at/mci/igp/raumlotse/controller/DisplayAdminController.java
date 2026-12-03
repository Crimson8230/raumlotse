package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.dto.AuthenticatedUser;
import at.mci.igp.raumlotse.domain.DisplayDevice;
import at.mci.igp.raumlotse.domain.Room;
import at.mci.igp.raumlotse.dto.DisplayDeviceResponse;
import at.mci.igp.raumlotse.dto.DisplayPairRequest;
import at.mci.igp.raumlotse.dto.DisplayTokenResponse;
import at.mci.igp.raumlotse.service.DisplayDeviceService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.RequestBody;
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
    private final DisplayDeviceService devices;

    public DisplayAdminController(DisplayTokenService tokens, RoomRepository rooms, DisplayDeviceService devices) {
        this.tokens = tokens;
        this.rooms = rooms;
        this.devices = devices;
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

    @GetMapping("/api/admin/display-devices")
    public List<DisplayDeviceResponse> listDevices() {
        List<DisplayDevice> all = devices.list();
        Map<java.util.UUID, Room> roomsById = rooms.findAllById(all.stream().map(DisplayDevice::getRoomId)
                .filter(java.util.Objects::nonNull).toList()).stream().collect(Collectors.toMap(Room::getId, Function.identity()));
        return all.stream().map(d -> toResponse(d, d.getRoomId() == null ? null : roomsById.get(d.getRoomId()))).toList();
    }

    private DisplayDeviceResponse toResponse(DisplayDevice d, Room room) {
        String state = d.getRoomId() == null ? "UNPAIRED" : tokens.hasActiveToken(d.getRoomId()) ? "PAIRED" : "NOT_AUTHORIZED";
        return new DisplayDeviceResponse(d.getFriendlyId(), d.getDeviceId(), state, d.getRoomId(),
                room == null ? null : room.getName(), room == null ? null : room.getFloor().getBuilding().getName(),
                room == null ? null : room.getFloor().getName(), d.getLastSeenAt(), d.getBatteryVoltage(), d.getRssi(),
                d.getFirmwareVersion(), d.getCreatedAt());
    }

    /** Pairs the device with the room; the room's display token is created if it has none. */
    @PutMapping("/api/admin/display-devices/{friendlyId}/room")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void pair(@PathVariable String friendlyId, @Valid @RequestBody DisplayPairRequest request, Authentication authentication) {
        requireRoom(request.roomId());
        if (devices.pair(friendlyId, request.roomId(), userId(authentication)).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Display nicht gefunden.");
        }
        log.info("Display {} paired with room {}", friendlyId, request.roomId());
    }

    @DeleteMapping("/api/admin/display-devices/{friendlyId}/room")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unpair(@PathVariable String friendlyId) {
        if (!devices.unpair(friendlyId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Display nicht gefunden.");
        }
        log.info("Display {} unpaired", friendlyId);
    }
}
