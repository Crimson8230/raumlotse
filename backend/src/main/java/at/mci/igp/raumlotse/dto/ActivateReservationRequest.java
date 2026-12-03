package at.mci.igp.raumlotse.dto;

import at.mci.igp.raumlotse.domain.CheckInMethod;

/** Optional body of the in-app check-in; without a method the check-in counts as {@code MANUAL} (feature 029). */
public record ActivateReservationRequest(CheckInMethod method) {
}
