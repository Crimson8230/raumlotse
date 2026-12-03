package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.service.DisplayTokenService;
import at.mci.igp.raumlotse.service.DoorSignService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Door-sign data (feature 026): by display token for kiosk browsers, by session for signed-in users in the app. */
@RestController
public class DoorSignController {

    private final DisplayTokenService tokens;
    private final DoorSignService signs;
    private final DisplayRequestGuard guard;

    public DoorSignController(DisplayTokenService tokens, DoorSignService signs, DisplayRequestGuard guard) {
        this.tokens = tokens;
        this.signs = signs;
        this.guard = guard;
    }

    /** Feed of exactly the room the bearer token belongs to. */
    @GetMapping("/api/door-sign")
    public ResponseEntity<?> byToken(@RequestHeader(value = "Authorization", required = false) String authorization,
            HttpServletRequest request) {
        var limited = guard.limit(request);
        if (limited.isPresent()) {
            return limited.get();
        }
        String secret = authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                ? authorization.substring(7).trim() : null;
        return tokens.verify(secret)
                .<ResponseEntity<?>>map(roomId -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(signs.build(roomId)))
                .orElseGet(() -> guard.unauthorized(request));
    }

    /** Same data for signed-in users (route /rooms/:roomId/display); permission READ like the room itself. */
    @GetMapping("/api/rooms/{roomId}/door-sign")
    public ResponseEntity<?> bySession(@PathVariable UUID roomId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(signs.build(roomId));
    }
}
