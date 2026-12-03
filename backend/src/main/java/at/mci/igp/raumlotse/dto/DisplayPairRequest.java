package at.mci.igp.raumlotse.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record DisplayPairRequest(@NotNull(message = "Raum ist ein Pflichtfeld") UUID roomId) {
}
