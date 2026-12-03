package at.mci.igp.raumlotse.dto;

/** Position of the entrance as fractions of the map; the range is checked in the service (422, not 400). */
public record EntrancePositionRequest(Double x, Double y) {
}
