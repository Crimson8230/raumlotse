package at.mci.igp.raumlotse.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Fixed-window limiter (per minute) for the public display endpoints (feature 026); in memory, no dependency. */
@Component
public class DisplayRateLimiter {

    public record Decision(boolean allowed, long retryAfterSeconds) {}

    private static final long WINDOW_SECONDS = 60;

    private static final class Window {
        Instant start;
        int count;
        Window(Instant start) { this.start = start; }
    }

    private final Clock clock;
    private final int perMinute;
    private final int failuresPerMinute;
    private final Map<String, Window> requests = new ConcurrentHashMap<>();
    private final Map<String, Window> failures = new ConcurrentHashMap<>();

    @Autowired
    public DisplayRateLimiter(Clock clock, @Value("${display.rate-limit-per-minute:30}") int perMinute) {
        this(clock, perMinute, Math.max(1, Math.min(10, perMinute / 3)));
    }

    DisplayRateLimiter(Clock clock, int perMinute, int failuresPerMinute) {
        this.clock = clock;
        this.perMinute = perMinute;
        this.failuresPerMinute = failuresPerMinute;
    }

    public Decision tryAcquire(String key) {
        Instant now = clock.instant();
        Window w = requests.compute(key, (k, old) -> current(old, now, true));
        evict(now);
        return decision(w, perMinute, now);
    }

    public void recordFailure(String key) {
        Instant now = clock.instant();
        failures.compute(key, (k, old) -> current(old, now, true));
    }

    public boolean failureBlocked(String key) {
        Window w = failures.get(key);
        Instant now = clock.instant();
        return w != null && !expired(w, now) && w.count >= failuresPerMinute;
    }

    int trackedKeys() {
        return requests.size();
    }

    private Window current(Window old, Instant now, boolean count) {
        Window w = old == null || expired(old, now) ? new Window(now) : old;
        if (count) w.count++;
        return w;
    }

    private boolean expired(Window w, Instant now) {
        return now.isAfter(w.start.plusSeconds(WINDOW_SECONDS));
    }

    private Decision decision(Window w, int limit, Instant now) {
        if (w.count <= limit) return new Decision(true, 0);
        long left = Math.max(1, w.start.plusSeconds(WINDOW_SECONDS).getEpochSecond() - now.getEpochSecond());
        return new Decision(false, left);
    }

    private void evict(Instant now) {
        for (Map<String, Window> map : java.util.List.of(requests, failures)) {
            Iterator<Map.Entry<String, Window>> it = map.entrySet().iterator();
            while (it.hasNext()) {
                if (now.isAfter(it.next().getValue().start.plusSeconds(2 * WINDOW_SECONDS))) it.remove();
            }
        }
    }
}
