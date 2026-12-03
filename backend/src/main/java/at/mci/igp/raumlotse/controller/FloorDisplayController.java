package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.service.FloorDisplayFeedService;
import at.mci.igp.raumlotse.service.FloorDisplayTokenService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Floor display feed by display token (feature 027) for kiosk browsers. The token arrives in the Authorization header,
 * the page reads it from the URL fragment, so it never reaches a server log. Same guard as the door sign: rate limit
 * and one identical 401 for every kind of invalid credential.
 */
@RestController
public class FloorDisplayController {

    private final FloorDisplayTokenService tokens;
    private final FloorDisplayFeedService feeds;
    private final DisplayRequestGuard guard;

    public FloorDisplayController(FloorDisplayTokenService tokens, FloorDisplayFeedService feeds,
            DisplayRequestGuard guard) {
        this.tokens = tokens;
        this.feeds = feeds;
        this.guard = guard;
    }

    /** Feed of exactly the floor of the display the bearer token belongs to. */
    @GetMapping("/api/floor-display")
    public ResponseEntity<?> byToken(@RequestHeader(value = "Authorization", required = false) String authorization,
            HttpServletRequest request) {
        var limited = guard.limit(request);
        if (limited.isPresent()) {
            return limited.get();
        }
        String secret = authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                ? authorization.substring(7).trim() : null;
        return tokens.verify(secret)
                .<ResponseEntity<?>>map(displayId -> ResponseEntity.ok().cacheControl(CacheControl.noStore())
                        .body(feeds.build(displayId)))
                .orElseGet(() -> guard.unauthorized(request));
    }
}
