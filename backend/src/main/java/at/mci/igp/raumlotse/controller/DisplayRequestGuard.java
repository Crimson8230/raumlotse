package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.dto.Problem;
import at.mci.igp.raumlotse.service.DisplayRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;

/**
 * Shared checks of the public display endpoints (feature 026): per-client rate limiting and one identical 401 answer
 * for missing, unknown and revoked credentials, so that nothing reveals which rooms or devices exist.
 */
@Component
public class DisplayRequestGuard {

    public static final String UNAUTHORIZED_CODE = "DISPLAY_UNAUTHORIZED";

    private final DisplayRateLimiter limiter;
    private final int trustedProxyHops;

    public DisplayRequestGuard(DisplayRateLimiter limiter,
            @org.springframework.beans.factory.annotation.Value("${display.trust-proxy-hops:1}") int trustedProxyHops) {
        this.limiter = limiter;
        this.trustedProxyHops = trustedProxyHops;
    }

    /**
     * The client key for limiting. Behind a proxy such as CloudFront, which appends the viewer's address to
     * {@code X-Forwarded-For}, the entry {@code display.trust-proxy-hops} places from the end is used: entries further
     * left are supplied by the client and could be made up to evade the limit. Without that header (or with 0 hops)
     * it is the address of the connection.
     */
    public String clientOf(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (trustedProxyHops > 0 && forwarded != null && !forwarded.isBlank()) {
            String[] parts = forwarded.split(",");
            int index = parts.length - trustedProxyHops;
            if (index >= 0 && !parts[index].isBlank()) {
                return parts[index].trim();
            }
        }
        return request.getRemoteAddr();
    }

    /** Empty if the request may proceed; otherwise the 429 answer. */
    public Optional<ResponseEntity<Problem>> limit(HttpServletRequest request) {
        String client = clientOf(request);
        var decision = limiter.tryAcquire(client);
        if (!decision.allowed() || limiter.failureBlocked(client)) {
            long retry = decision.allowed() ? 60 : decision.retryAfterSeconds();
            return Optional.of(ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, Long.toString(retry))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Problem.of(429, "Too Many Requests", "Zu viele Anfragen. Bitte später erneut versuchen.",
                            "DISPLAY_RATE_LIMITED", (int) retry)));
        }
        return Optional.empty();
    }

    /** Counts a failed credential and returns the uniform 401 answer. */
    public ResponseEntity<Problem> unauthorized(HttpServletRequest request) {
        limiter.recordFailure(clientOf(request));
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Problem.of(401, "Unauthorized", "Nicht autorisiert.", UNAUTHORIZED_CODE));
    }
}
