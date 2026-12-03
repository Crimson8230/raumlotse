package at.mci.igp.raumlotse.dto;

import at.mci.igp.raumlotse.domain.Reservation;
import at.mci.igp.raumlotse.domain.ReservationStatus;
import at.mci.igp.raumlotse.domain.RoomDeviceKind;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReservationResponse(
        UUID id,
        UUID roomId,
        String roomName,
        Instant startTime,
        Instant endTime,
        ReservationStatus status,
        SeatingArrangementResponse seatingArrangement,
        Integer expectedAttendees,
        List<EquipmentTypeResponse> additionalEquipment,
        String note,
        String createdBy,
        String reservedFor,
        Instant createdAt,
        boolean ownedByMe,
        String eventTitle,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<RoomDeviceKind> failedDevices) {
    /** Compatibility constructor without the failed devices (feature 029 added them last; only set by the check-in). */
    public ReservationResponse(
            UUID id,
            UUID roomId,
            String roomName,
            Instant startTime,
            Instant endTime,
            ReservationStatus status,
            SeatingArrangementResponse seatingArrangement,
            Integer expectedAttendees,
            List<EquipmentTypeResponse> additionalEquipment,
            String note,
            String createdBy,
            String reservedFor,
            Instant createdAt,
            boolean ownedByMe,
            String eventTitle) {
        this(id, roomId, roomName, startTime, endTime, status, seatingArrangement, expectedAttendees,
                additionalEquipment, note, createdBy, reservedFor, createdAt, ownedByMe, eventTitle, null);
    }

    /** The same reservation, reporting the devices that did not acknowledge the check-in (feature 029). */
    public ReservationResponse withFailedDevices(List<RoomDeviceKind> failed) {
        return new ReservationResponse(id, roomId, roomName, startTime, endTime, status, seatingArrangement,
                expectedAttendees, additionalEquipment, note, createdBy, reservedFor, createdAt, ownedByMe, eventTitle,
                failed);
    }

    /** Compatibility constructor without the event title (feature 022 added it last). */
    public ReservationResponse(
            UUID id,
            UUID roomId,
            String roomName,
            Instant startTime,
            Instant endTime,
            ReservationStatus status,
            SeatingArrangementResponse seatingArrangement,
            Integer expectedAttendees,
            List<EquipmentTypeResponse> additionalEquipment,
            String note,
            String createdBy,
            String reservedFor,
            Instant createdAt,
            boolean ownedByMe) {
        this(id, roomId, roomName, startTime, endTime, status, seatingArrangement, expectedAttendees,
                additionalEquipment, note, createdBy, reservedFor, createdAt, ownedByMe, null);
    }

    public ReservationResponse(
            UUID id,
            UUID roomId,
            String roomName,
            Instant startTime,
            Instant endTime,
            ReservationStatus status,
            SeatingArrangementResponse seatingArrangement,
            Integer expectedAttendees,
            List<EquipmentTypeResponse> additionalEquipment,
            String note,
            String createdBy,
            String reservedFor,
            Instant createdAt) {
        this(id, roomId, roomName, startTime, endTime, status, seatingArrangement, expectedAttendees,
                additionalEquipment, note, createdBy, reservedFor, createdAt, false);
    }

    public ReservationResponse(
            UUID id,
            UUID roomId,
            String roomName,
            Instant startTime,
            Instant endTime,
            ReservationStatus status,
            SeatingArrangementResponse seatingArrangement,
            Integer expectedAttendees,
            List<EquipmentTypeResponse> additionalEquipment,
            String note,
            String createdBy,
            Instant createdAt) {
        this(id, roomId, roomName, startTime, endTime, status, seatingArrangement, expectedAttendees,
                additionalEquipment, note, createdBy, createdBy, createdAt, false);
    }

    /** Full details. {@code ownedByMe} tells the caller whether it created the reservation. */
    public static ReservationResponse from(Reservation reservation, boolean ownedByMe) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getRoom().getId(),
                reservation.getRoom().getName(),
                reservation.getStartTime(),
                reservation.getEndTime(),
                reservation.getStatus(),
                SeatingArrangementResponse.from(reservation.getSeatingArrangement()),
                reservation.getExpectedAttendees(),
                reservation.getAdditionalEquipment().stream().map(EquipmentTypeResponse::from).toList(),
                reservation.getNote(),
                reservation.getCreatedBy(),
                reservation.getReservedFor(),
                reservation.getCreatedAt(),
                ownedByMe,
                reservation.getEventTitle());
    }

    public static ReservationResponse from(Reservation reservation) {
        return from(reservation, false);
    }

    /** Occupancy and public event title only: no person, note, equipment or creation data of somebody else's reservation. */
    public static ReservationResponse redacted(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getRoom().getId(),
                reservation.getRoom().getName(),
                reservation.getStartTime(),
                reservation.getEndTime(),
                reservation.getStatus(),
                null,
                null,
                List.of(),
                null,
                null,
                null,
                null,
                false,
                publicTitle(reservation));
    }

    /** The title is public only while the reservation still occupies the room (not cancelled or expired). */
    private static String publicTitle(Reservation reservation) {
        ReservationStatus status = reservation.getStatus();
        return status == ReservationStatus.CANCELLED || status == ReservationStatus.EXPIRED
                ? null : reservation.getEventTitle();
    }
}
