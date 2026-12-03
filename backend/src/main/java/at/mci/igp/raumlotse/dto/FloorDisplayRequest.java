package at.mci.igp.raumlotse.dto;

/** Name of a floor display; validated in the service (1 to 80 characters after trimming). */
public record FloorDisplayRequest(String name) {
}
