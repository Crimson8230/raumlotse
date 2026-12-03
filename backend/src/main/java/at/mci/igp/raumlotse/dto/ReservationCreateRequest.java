package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReservationCreateRequest(
        @NotNull @Future Instant startTime,
        @NotNull Instant endTime,
        @NotNull UUID seatingArrangementId,
        @NotNull @Min(1) Integer expectedAttendees,
        List<UUID> additionalEquipmentTypeIds,
        @Size(max = 2000) String note,
        @NotBlank @Size(max = 255) String reservedFor,
        @NotBlank @Size(max = 100) @Pattern(regexp = "[^\\p{Cc}]*", message = "darf keine Steuerzeichen oder Zeilenumbrüche enthalten")
        String eventTitle,
        Boolean emailNotification) {

    @JsonCreator
    public ReservationCreateRequest {
        emailNotification = Boolean.TRUE.equals(emailNotification);
    }

    public ReservationCreateRequest(
            Instant startTime,
            Instant endTime,
            UUID seatingArrangementId,
            Integer expectedAttendees,
            List<UUID> additionalEquipmentTypeIds,
            String note,
            String reservedFor,
            String eventTitle) {
        this(startTime, endTime, seatingArrangementId, expectedAttendees, additionalEquipmentTypeIds, note,
                reservedFor, eventTitle, Boolean.FALSE);
    }

    public String createdBy() {
        return reservedFor;
    }
}
