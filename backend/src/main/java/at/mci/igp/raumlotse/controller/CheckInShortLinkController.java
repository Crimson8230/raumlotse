package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.service.RoomCheckInCodeService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Short link of the door-sign QR code (feature 026): {@code /api/c/<code>} leads to the room's check-in page (sign-in required there). */
@RestController
public class CheckInShortLinkController {

    private final RoomCheckInCodeService codes;
    private final DisplayRequestGuard guard;

    public CheckInShortLinkController(RoomCheckInCodeService codes, DisplayRequestGuard guard) {
        this.codes = codes;
        this.guard = guard;
    }

    @GetMapping("/api/c/{code}")
    public ResponseEntity<?> redirect(@PathVariable String code, HttpServletRequest request) {
        var limited = guard.limit(request);
        if (limited.isPresent()) {
            return limited.get();
        }
        return codes.roomOf(code)
                .<ResponseEntity<?>>map(id -> ResponseEntity.status(HttpStatus.FOUND)
                        .header(HttpHeaders.LOCATION, "/rooms/" + id + "/check-in?method=qr").build())
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }
}
