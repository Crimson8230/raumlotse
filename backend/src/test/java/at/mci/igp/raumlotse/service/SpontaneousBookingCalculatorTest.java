package at.mci.igp.raumlotse.service;

import static org.assertj.core.api.Assertions.assertThat;

import at.mci.igp.raumlotse.domain.Reservation;
import at.mci.igp.raumlotse.dto.CheckInPreviewResponse.Spontaneous;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SpontaneousBookingCalculatorTest {
    private static final Instant NOW = Instant.parse("2026-10-09T08:00:20Z");

    private static Reservation ending(String end) {
        Reservation reservation = new Reservation();
        reservation.setEndTime(Instant.parse(end));
        return reservation;
    }

    @Test
    void freeRoomWithoutFollowUpSuggestsNextFullMinuteForSixtyMinutes() {
        Spontaneous result = SpontaneousBookingCalculator.compute(NOW, List.of(), Optional.empty());

        assertThat(result.free()).isTrue();
        assertThat(result.bookable()).isTrue();
        assertThat(result.busyUntil()).isNull();
        assertThat(result.suggestedStart()).isEqualTo(Instant.parse("2026-10-09T08:01:00Z"));
        assertThat(result.suggestedEnd()).isEqualTo(Instant.parse("2026-10-09T09:01:00Z"));
    }

    @Test
    void nowExactlyOnFullMinuteStartsOneMinuteLaterBecauseTheServerRequiresTheFuture() {
        Spontaneous result = SpontaneousBookingCalculator.compute(Instant.parse("2026-10-09T08:00:00Z"), List.of(),
                Optional.empty());

        assertThat(result.suggestedStart()).isEqualTo(Instant.parse("2026-10-09T08:01:00Z"));
    }

    @Test
    void followUpWithinTheHourLimitsTheEnd() {
        Spontaneous result = SpontaneousBookingCalculator.compute(NOW, List.of(),
                Optional.of(Instant.parse("2026-10-09T08:30:00Z")));

        assertThat(result.bookable()).isTrue();
        assertThat(result.suggestedEnd()).isEqualTo(Instant.parse("2026-10-09T08:30:00Z"));
    }

    @Test
    void followUpBeginningExactlyAtTheSuggestedStartLeavesNoRoom() {
        Spontaneous result = SpontaneousBookingCalculator.compute(NOW, List.of(),
                Optional.of(Instant.parse("2026-10-09T08:01:00Z")));

        assertThat(result.free()).isTrue();
        assertThat(result.bookable()).isFalse();
        assertThat(result.suggestedStart()).isNull();
        assertThat(result.suggestedEnd()).isNull();
    }

    @Test
    void followUpBeginningBeforeTheSuggestedStartLeavesNoRoom() {
        Spontaneous result = SpontaneousBookingCalculator.compute(NOW, List.of(),
                Optional.of(Instant.parse("2026-10-09T08:00:50Z")));

        assertThat(result.bookable()).isFalse();
    }

    @Test
    void ongoingBookingOfAnotherPersonMakesTheRoomBusyUntilTheLatestEnd() {
        Spontaneous result = SpontaneousBookingCalculator.compute(NOW,
                List.of(ending("2026-10-09T08:30:00Z"), ending("2026-10-09T08:45:00Z")), Optional.empty());

        assertThat(result.free()).isFalse();
        assertThat(result.bookable()).isFalse();
        assertThat(result.busyUntil()).isEqualTo(Instant.parse("2026-10-09T08:45:00Z"));
        assertThat(result.suggestedStart()).isNull();
    }
}
