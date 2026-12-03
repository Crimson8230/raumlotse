package at.mci.igp.raumlotse.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class DisplayRateLimiterTest {

    static class TestClock extends Clock {
        Instant now = Instant.parse("2026-12-03T10:00:00Z");
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final TestClock clock = new TestClock();
    private final DisplayRateLimiter limiter = new DisplayRateLimiter(clock, 3, 2);

    @Test
    void allowsTheConfiguredNumberPerMinuteThenRejectsWithRetryAfter() {
        for (int i = 0; i < 3; i++) assertThat(limiter.tryAcquire("ip-1").allowed()).isTrue();
        var rejected = limiter.tryAcquire("ip-1");
        assertThat(rejected.allowed()).isFalse();
        assertThat(rejected.retryAfterSeconds()).isBetween(1L, 60L);
    }

    @Test
    void keysAreIndependentAndTheWindowResets() {
        for (int i = 0; i < 3; i++) limiter.tryAcquire("a");
        assertThat(limiter.tryAcquire("b").allowed()).isTrue();
        clock.now = clock.now.plusSeconds(61);
        assertThat(limiter.tryAcquire("a").allowed()).isTrue();
    }

    @Test
    void failedAttemptsHaveTheirOwnStricterBucket() {
        assertThat(limiter.failureBlocked("ip")).isFalse();
        limiter.recordFailure("ip");
        limiter.recordFailure("ip");
        assertThat(limiter.failureBlocked("ip")).isTrue();
        assertThat(limiter.failureBlocked("other")).isFalse();
        clock.now = clock.now.plusSeconds(61);
        assertThat(limiter.failureBlocked("ip")).isFalse();
    }

    @Test
    void forgetsOldEntries() {
        limiter.tryAcquire("a");
        clock.now = clock.now.plusSeconds(600);
        limiter.tryAcquire("b");
        assertThat(limiter.trackedKeys()).isEqualTo(1);
    }
}
