package at.mci.igp.raumlotse.dto;

import java.time.Instant;

/**
 * Whether a booking can be checked in right now (feature 029). {@code opensAt} and {@code detail} explain, when not,
 * from when check-in is possible.
 */
public record ReservationCheckInStateResponse(boolean canCheckInNow, Instant opensAt, String detail) {
}
