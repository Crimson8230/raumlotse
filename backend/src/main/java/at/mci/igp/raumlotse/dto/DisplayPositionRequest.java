package at.mci.igp.raumlotse.dto;

/** Position of a floor display as fractions of the map; range is checked in the service (422, not 400). */
public record DisplayPositionRequest(Double x, Double y) {
}
