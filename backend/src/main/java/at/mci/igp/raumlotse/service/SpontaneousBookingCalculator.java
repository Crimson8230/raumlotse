package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.Reservation;
import at.mci.igp.raumlotse.dto.CheckInPreviewResponse.Spontaneous;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Whether a room can be booked spontaneously right now, and with which times (feature 029). Pure logic; the result
 * carries no booking data of other people.
 */
final class SpontaneousBookingCalculator {
    /** Fixed default duration of a spontaneous booking (FR-006); not configurable. */
    static final Duration DEFAULT_DURATION = Duration.ofMinutes(60);

    private SpontaneousBookingCalculator() {
    }

    /**
     * @param ongoing   reservations covering {@code now} (any person)
     * @param nextStart start of the earliest reservation of the room that has not begun yet
     */
    static Spontaneous compute(Instant now, List<Reservation> ongoing, Optional<Instant> nextStart) {
        if (!ongoing.isEmpty()) {
            Instant busyUntil = ongoing.stream().map(Reservation::getEndTime).max(Comparator.naturalOrder()).orElseThrow();
            return new Spontaneous(false, busyUntil, false, null, null);
        }
        // The server requires a start strictly in the future, so a "now" exactly on a minute moves to the next one.
        Instant start = now.truncatedTo(ChronoUnit.MINUTES).plus(1, ChronoUnit.MINUTES);
        if (nextStart.isPresent() && !nextStart.get().isAfter(start)) {
            return new Spontaneous(true, null, false, null, null);
        }
        Instant end = start.plus(DEFAULT_DURATION);
        if (nextStart.isPresent() && nextStart.get().isBefore(end)) {
            end = nextStart.get();
        }
        return new Spontaneous(true, null, true, start, end);
    }
}
