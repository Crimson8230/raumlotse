package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.TestActors;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import at.mci.igp.raumlotse.domain.Building;
import at.mci.igp.raumlotse.domain.EntityStatus;
import at.mci.igp.raumlotse.domain.EquipmentType;
import at.mci.igp.raumlotse.domain.Floor;
import at.mci.igp.raumlotse.domain.Reservation;
import at.mci.igp.raumlotse.domain.ReservationStatus;
import at.mci.igp.raumlotse.domain.Room;
import at.mci.igp.raumlotse.domain.SeatingArrangement;
import at.mci.igp.raumlotse.dto.ReservationCreateRequest;
import at.mci.igp.raumlotse.dto.ReservationResponse;
import at.mci.igp.raumlotse.dto.ReservationSweepResponse;
import at.mci.igp.raumlotse.dto.ReservationUpdateRequest;
import at.mci.igp.raumlotse.exception.ConflictException;
import at.mci.igp.raumlotse.exception.NotFoundException;
import at.mci.igp.raumlotse.repository.EquipmentTypeRepository;
import at.mci.igp.raumlotse.repository.ReservationRepository;
import at.mci.igp.raumlotse.repository.RoomRepository;
import at.mci.igp.raumlotse.repository.SeatingArrangementRepository;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private SeatingArrangementRepository seatingArrangementRepository;

    @Mock
    private EquipmentTypeRepository equipmentTypeRepository;

    @Mock
    private RoomAutomationService roomAutomation;

    @Mock
    private CheckInSettingsService checkInSettings;

    private ReservationService reservationService;
    private Clock clock;
    private Instant fixedNow;

    private Room activeRoom;
    private SeatingArrangement seatingArrangement;
    private UUID roomId;
    private UUID seatingArrangementId;

    @BeforeEach
    void setUp() throws Exception {
        fixedNow = Instant.parse("2026-09-23T10:10:00Z");
        clock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        reservationService = new ReservationService(
                reservationRepository,
                roomRepository,
                seatingArrangementRepository,
                equipmentTypeRepository,
                clock,
                roomAutomation,
                checkInSettings);
        org.mockito.Mockito.lenient().when(checkInSettings.current()).thenReturn(CheckInPolicy.DEFAULT);
        org.mockito.Mockito.lenient().when(roomAutomation.prepare(any()))
                .thenReturn(new RoomAutomationService.AutomationResult(List.of()));
        org.mockito.Mockito.lenient().when(roomAutomation.release(any()))
                .thenReturn(new RoomAutomationService.AutomationResult(List.of()));

        roomId = UUID.randomUUID();
        seatingArrangementId = UUID.randomUUID();

        activeRoom = new Room("Room 101", new Floor(new Building("Main"), "1"));
        setField(activeRoom, "id", roomId);

        seatingArrangement = new SeatingArrangement("Theater", 40);
        setField(seatingArrangement, "id", seatingArrangementId);
        activeRoom.replaceSeatingArrangements(List.of(seatingArrangement));
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    @Test
    void createReservation_successful() {
        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(2, ChronoUnit.HOURS);
        ReservationCreateRequest request = new ReservationCreateRequest(
                start, end, seatingArrangementId, 25, List.of(), "Team Sync", "Jane Doe", "Testveranstaltung");

        when(roomRepository.findByIdForUpdate(roomId)).thenReturn(Optional.of(activeRoom));
        when(reservationRepository.findConflictingReservations(roomId, start, end)).thenReturn(List.of());
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(invocation -> {
            Reservation r = invocation.getArgument(0);
            setField(r, "id", UUID.randomUUID());
            setField(r, "createdAt", Instant.now());
            return r;
        });

        ReservationResponse response = reservationService.createReservation(roomId, request, TestActors.creatorOf(request));

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(response.roomName()).isEqualTo("Room 101");
        assertThat(response.expectedAttendees()).isEqualTo(25);
        assertThat(response.createdBy()).isEqualTo("Jane Doe");
    }

    @Test
    void createReservation_conflictThrows409() {
        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(2, ChronoUnit.HOURS);
        ReservationCreateRequest request = new ReservationCreateRequest(
                start, end, seatingArrangementId, 25, List.of(), null, "Jane Doe", "Testveranstaltung");

        when(roomRepository.findByIdForUpdate(roomId)).thenReturn(Optional.of(activeRoom));
        Reservation existing = new Reservation();
        existing.setStartTime(start);
        existing.setEndTime(end);
        when(reservationRepository.findConflictingReservations(roomId, start, end)).thenReturn(List.of(existing));

        assertThatThrownBy(() -> reservationService.createReservation(roomId, request, TestActors.creatorOf(request)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Terminkonflikt")
                .hasMessageContaining("bereits belegt")
                .satisfies(ex -> org.assertj.core.api.Assertions.assertThat(((ConflictException) ex).getCode())
                        .isEqualTo("ROOM_UNAVAILABLE"));
    }

    @Test
    void createReservation_backToBackZeroBufferAllowed() {
        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(1, ChronoUnit.HOURS);
        ReservationCreateRequest request = new ReservationCreateRequest(
                start, end, seatingArrangementId, 25, List.of(), null, "Jane Doe", "Testveranstaltung");

        when(roomRepository.findByIdForUpdate(roomId)).thenReturn(Optional.of(activeRoom));
        // Half-open interval [start, end) means no conflict if existing end == new start or existing start == new end
        when(reservationRepository.findConflictingReservations(roomId, start, end)).thenReturn(List.of());
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(invocation -> {
            Reservation r = invocation.getArgument(0);
            setField(r, "id", UUID.randomUUID());
            setField(r, "createdAt", Instant.now());
            return r;
        });

        ReservationResponse response = reservationService.createReservation(roomId, request, TestActors.creatorOf(request));
        assertThat(response.status()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    void createReservation_exceedsSeatingCapacityThrowsIllegalArgument() {
        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(2, ChronoUnit.HOURS);
        // maxCapacity is 40, requested is 45
        ReservationCreateRequest request = new ReservationCreateRequest(
                start, end, seatingArrangementId, 45, List.of(), null, "Jane Doe", "Testveranstaltung");

        when(roomRepository.findByIdForUpdate(roomId)).thenReturn(Optional.of(activeRoom));

        assertThatThrownBy(() -> reservationService.createReservation(roomId, request, TestActors.creatorOf(request)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Kapazität");
    }

    @Test
    void createReservation_roomDeactivatedThrowsConflictException() {
        activeRoom.setStatus(EntityStatus.DEACTIVATED);
        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(2, ChronoUnit.HOURS);
        ReservationCreateRequest request = new ReservationCreateRequest(
                start, end, seatingArrangementId, 20, List.of(), null, "Jane Doe", "Testveranstaltung");

        when(roomRepository.findByIdForUpdate(roomId)).thenReturn(Optional.of(activeRoom));

        assertThatThrownBy(() -> reservationService.createReservation(roomId, request, TestActors.creatorOf(request)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("deaktiviert");
    }

    @Test
    void createReservation_pastStartTimeThrowsIllegalArgument() {
        Instant pastStart = fixedNow.minus(1, ChronoUnit.HOURS);
        Instant end = fixedNow.plus(1, ChronoUnit.HOURS);
        ReservationCreateRequest request = new ReservationCreateRequest(
                pastStart, end, seatingArrangementId, 20, List.of(), null, "Jane Doe", "Testveranstaltung");

        assertThatThrownBy(() -> reservationService.createReservation(roomId, request, TestActors.creatorOf(request)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Zukunft");
    }

    @Test
    void createReservation_endTimeBeforeStartTimeThrowsIllegalArgument() {
        Instant start = Instant.now().plus(2, ChronoUnit.HOURS);
        Instant end = Instant.now().plus(1, ChronoUnit.HOURS);
        ReservationCreateRequest request = new ReservationCreateRequest(
                start, end, seatingArrangementId, 20, List.of(), null, "Jane Doe", "Testveranstaltung");

        assertThatThrownBy(() -> reservationService.createReservation(roomId, request, TestActors.creatorOf(request)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ende");
    }

    @Test
    void getAvailableEquipment_filtersInstalledAndDeactivated() throws Exception {
        UUID micId = UUID.randomUUID();
        EquipmentType mic = new EquipmentType("Microphone");
        setField(mic, "id", micId);
        mic.setStatus(EntityStatus.ACTIVE);
        activeRoom.setEquipmentTypes(List.of(mic));

        UUID projectorId = UUID.randomUUID();
        EquipmentType projector = new EquipmentType("Projector");
        setField(projector, "id", projectorId);
        projector.setStatus(EntityStatus.ACTIVE);

        when(roomRepository.findById(roomId)).thenReturn(Optional.of(activeRoom));
        when(equipmentTypeRepository.findByStatus(EntityStatus.ACTIVE)).thenReturn(List.of(mic, projector));

        var result = reservationService.getAvailableEquipment(roomId);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo(projectorId);
        assertThat(result.get(0).name()).isEqualTo("Projector");
    }

    @Test
    void getAvailableEquipment_emptyWhenAllInstalled() throws Exception {
        UUID micId = UUID.randomUUID();
        EquipmentType mic = new EquipmentType("Microphone");
        setField(mic, "id", micId);
        mic.setStatus(EntityStatus.ACTIVE);
        activeRoom.setEquipmentTypes(List.of(mic));

        when(roomRepository.findById(roomId)).thenReturn(Optional.of(activeRoom));
        when(equipmentTypeRepository.findByStatus(EntityStatus.ACTIVE)).thenReturn(List.of(mic));

        var result = reservationService.getAvailableEquipment(roomId);

        assertThat(result).isEmpty();
    }

    @Test
    void createReservation_deactivatedEquipmentThrowsIllegalArgument() throws Exception {
        UUID deactId = UUID.randomUUID();
        EquipmentType deactivatedEq = new EquipmentType("Old Cam");
        setField(deactivatedEq, "id", deactId);
        deactivatedEq.setStatus(EntityStatus.DEACTIVATED);

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(2, ChronoUnit.HOURS);
        ReservationCreateRequest request = new ReservationCreateRequest(
                start, end, seatingArrangementId, 20, List.of(deactId), null, "Jane Doe", "Testveranstaltung");

        when(roomRepository.findByIdForUpdate(roomId)).thenReturn(Optional.of(activeRoom));
        when(reservationRepository.findConflictingReservations(eq(roomId), any(), any())).thenReturn(List.of());
        when(equipmentTypeRepository.findById(deactId)).thenReturn(Optional.of(deactivatedEq));

        assertThatThrownBy(() -> reservationService.createReservation(roomId, request, TestActors.creatorOf(request)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("deaktiviert");
    }

    @Test
    void createReservation_alreadyInstalledEquipmentThrowsIllegalArgument() throws Exception {
        UUID micId = UUID.randomUUID();
        EquipmentType mic = new EquipmentType("Microphone");
        setField(mic, "id", micId);
        mic.setStatus(EntityStatus.ACTIVE);
        activeRoom.setEquipmentTypes(List.of(mic));

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant end = start.plus(2, ChronoUnit.HOURS);
        ReservationCreateRequest request = new ReservationCreateRequest(
                start, end, seatingArrangementId, 20, List.of(micId), null, "Jane Doe", "Testveranstaltung");

        when(roomRepository.findByIdForUpdate(roomId)).thenReturn(Optional.of(activeRoom));
        when(reservationRepository.findConflictingReservations(eq(roomId), any(), any())).thenReturn(List.of());
        when(equipmentTypeRepository.findById(micId)).thenReturn(Optional.of(mic));

        assertThatThrownBy(() -> reservationService.createReservation(roomId, request, TestActors.creatorOf(request)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("fest installiert");
    }

    @Test
    void getReservationsForRoom_returnsMappedList() throws Exception {
        Reservation r = new Reservation();
        setField(r, "id", UUID.randomUUID());
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "startTime", Instant.now().plus(1, ChronoUnit.DAYS));
        setField(r, "endTime", Instant.now().plus(1, ChronoUnit.DAYS).plus(2, ChronoUnit.HOURS));
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "expectedAttendees", 20);
        setField(r, "createdBy", "Alice");
        setField(r, "createdAt", Instant.now());

        when(roomRepository.findById(roomId)).thenReturn(Optional.of(activeRoom));
        when(reservationRepository.findByRoomIdOrderByStartTimeAsc(roomId)).thenReturn(List.of(r));

        var list = reservationService.getReservationsForRoom(roomId, null, null, TestActors.ADMIN);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).createdBy()).isNull();
    }

    @Test
    void updateReservationMetadata_success() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement); // capacity 40
        setField(r, "startTime", Instant.now().plus(1, ChronoUnit.DAYS));
        setField(r, "endTime", Instant.now().plus(1, ChronoUnit.DAYS).plus(2, ChronoUnit.HOURS));
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "expectedAttendees", 20);
        setField(r, "createdBy", "Alice");
        setField(r, "eventTitle", "Altveranstaltung");
        setField(r, "createdAt", Instant.now());

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ReservationUpdateRequest update = new ReservationUpdateRequest(35, "Updated notes");
        ReservationResponse updated = reservationService.updateReservationMetadata(resId, update, TestActors.ADMIN);

        assertThat(updated.expectedAttendees()).isEqualTo(35);
        assertThat(updated.note()).isEqualTo("Updated notes");
    }

    @Test
    void updateReservationMetadata_exceedsCapacity_throwsIllegalArgument() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement); // capacity 40
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "eventTitle", "Altveranstaltung");

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));

        ReservationUpdateRequest update = new ReservationUpdateRequest(50, null);
        assertThatThrownBy(() -> reservationService.updateReservationMetadata(resId, update, TestActors.ADMIN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Kapazität");
    }

    @Test
    void updateReservationMetadata_activeStatus_throwsConflict() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", ReservationStatus.ACTIVE);

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));

        ReservationUpdateRequest update = new ReservationUpdateRequest(20, null);
        assertThatThrownBy(() -> reservationService.updateReservationMetadata(resId, update, TestActors.ADMIN))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("reservierte");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = ReservationStatus.class, names = {"EXPIRED", "COMPLETED", "CANCELLED"})
    void updateReservationMetadata_terminalStates_throwsConflict(ReservationStatus terminalStatus) throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", terminalStatus);

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));

        ReservationUpdateRequest update = new ReservationUpdateRequest(20, "Attempted update");
        assertThatThrownBy(() -> reservationService.updateReservationMetadata(resId, update, TestActors.ADMIN))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Nur reservierte Buchungen können bearbeitet werden");
    }

    @Test
    void activateReservation_fromReserved_success() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "expectedAttendees", 20);
        setField(r, "createdBy", "Alice");
        setField(r, "createdAt", Instant.now());
        setField(r, "startTime", fixedNow);
        setField(r, "endTime", fixedNow.plus(Duration.ofHours(1)));

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ReservationResponse res = reservationService.activateReservation(resId, TestActors.ADMIN);
        assertThat(res.status()).isEqualTo(ReservationStatus.ACTIVE);
    }

    @Test
    void activateReservation_recordsManualCheckIn() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "createdBy", "Alice");
        setField(r, "createdAt", Instant.now());
        setField(r, "startTime", fixedNow);
        setField(r, "endTime", fixedNow.plus(Duration.ofHours(1)));

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        reservationService.activateReservation(resId, TestActors.ADMIN);

        assertThat(r.getCheckInMethod()).isEqualTo(at.mci.igp.raumlotse.domain.CheckInMethod.MANUAL);
        assertThat(r.getCheckedInByUserId()).isEqualTo(TestActors.ADMIN.userId());
        assertThat(r.getCheckedInAt()).isEqualTo(fixedNow);
        verify(roomAutomation).prepare(r);
    }

    private Reservation reservedAt(Instant start) throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "createdBy", "Alice");
        setField(r, "createdAt", Instant.now());
        setField(r, "startTime", start);
        setField(r, "endTime", start.plus(Duration.ofHours(1)));
        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));
        lenient().when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        return r;
    }

    @Test
    void activateReservation_recordsTheGivenOnSiteMethod() throws Exception {
        Reservation r = reservedAt(fixedNow);

        reservationService.activateReservation(r.getId(), TestActors.ADMIN, at.mci.igp.raumlotse.domain.CheckInMethod.QR);

        assertThat(r.getCheckInMethod()).isEqualTo(at.mci.igp.raumlotse.domain.CheckInMethod.QR);
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.ACTIVE);
    }

    @Test
    void activateReservation_reportsDevicesThatDidNotAcknowledge() throws Exception {
        Reservation r = reservedAt(fixedNow);
        when(roomAutomation.prepare(r)).thenReturn(new RoomAutomationService.AutomationResult(
                List.of(at.mci.igp.raumlotse.domain.RoomDeviceKind.DOOR)));

        var response = reservationService.activateReservation(r.getId(), TestActors.ADMIN);

        assertThat(response.status()).isEqualTo(ReservationStatus.ACTIVE);
        assertThat(response.failedDevices()).containsExactly(at.mci.igp.raumlotse.domain.RoomDeviceKind.DOOR);
    }

    @Test
    void activateReservation_withoutMethodRecordsManual() throws Exception {
        Reservation r = reservedAt(fixedNow);

        reservationService.activateReservation(r.getId(), TestActors.ADMIN, null);

        assertThat(r.getCheckInMethod()).isEqualTo(at.mci.igp.raumlotse.domain.CheckInMethod.MANUAL);
    }

    @Test
    void checkInState_bookingStartingInTheNextMinuteCanBeCheckedInNow() throws Exception {
        Reservation r = reservedAt(fixedNow.plus(Duration.ofMinutes(1)));

        var state = reservationService.checkInState(r.getId(), TestActors.ADMIN);

        assertThat(state.canCheckInNow()).isTrue();
        assertThat(state.opensAt()).isNull();
        assertThat(state.detail()).isNull();
    }

    @Test
    void checkInState_bookingOutsideTheWindowNamesWhenCheckInOpens() throws Exception {
        Reservation r = reservedAt(fixedNow.plus(Duration.ofHours(2)));

        var state = reservationService.checkInState(r.getId(), TestActors.ADMIN);

        assertThat(state.canCheckInNow()).isFalse();
        assertThat(state.opensAt()).isEqualTo(fixedNow.plus(Duration.ofHours(2)).minus(Duration.ofMinutes(10)));
        assertThat(state.detail()).contains("Check-in ist ab").contains("Uhr möglich");
    }

    @Test
    void checkInState_roomStillOccupiedBeforeStartDelaysCheckIn() throws Exception {
        Reservation r = reservedAt(fixedNow.plus(Duration.ofMinutes(5)));
        Reservation other = new Reservation();
        setField(other, "id", UUID.randomUUID());
        setField(other, "endTime", fixedNow.plus(Duration.ofMinutes(3)));
        when(reservationRepository.findCovering(any(), any())).thenReturn(List.of(other));

        var state = reservationService.checkInState(r.getId(), TestActors.ADMIN);

        assertThat(state.canCheckInNow()).isFalse();
        assertThat(state.detail()).contains("noch belegt");
    }

    @Test
    void checkInState_ofForeignBookingIsRejected() throws Exception {
        Reservation r = reservedAt(fixedNow);
        setField(r, "createdByUserId", UUID.randomUUID());

        assertThatThrownBy(() -> reservationService.checkInState(r.getId(), new at.mci.igp.raumlotse.dto.Actor(UUID.randomUUID(), false)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void activateReservation_deviceFailureKeepsTheReservationActive() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "createdBy", "Alice");
        setField(r, "createdAt", Instant.now());
        setField(r, "startTime", fixedNow);
        setField(r, "endTime", fixedNow.plus(Duration.ofHours(1)));
        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(roomAutomation.prepare(r)).thenReturn(new RoomAutomationService.AutomationResult(
                List.of(at.mci.igp.raumlotse.domain.RoomDeviceKind.DOOR)));

        ReservationResponse res = reservationService.activateReservation(resId, TestActors.ADMIN);

        assertThat(res.status()).isEqualTo(ReservationStatus.ACTIVE);
    }

    @Test
    void activateReservation_rejectedActivationNeverPreparesTheRoom() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "status", ReservationStatus.COMPLETED);
        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> reservationService.activateReservation(resId, TestActors.ADMIN))
                .isInstanceOf(ConflictException.class);
        verify(roomAutomation, never()).prepare(any());
    }

    @Test
    void activateReservation_invalidPredecessor_throwsConflict() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "status", ReservationStatus.COMPLETED);

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> reservationService.activateReservation(resId, TestActors.ADMIN))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void completeReservation_fromActive_success() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", ReservationStatus.ACTIVE);
        setField(r, "expectedAttendees", 20);
        setField(r, "createdBy", "Alice");
        setField(r, "createdAt", Instant.now());

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ReservationResponse res = reservationService.completeReservation(resId, TestActors.ADMIN);
        assertThat(res.status()).isEqualTo(ReservationStatus.COMPLETED);
    }

    @Test
    void expireReservation_fromReserved_success() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "expectedAttendees", 20);
        setField(r, "createdBy", "Alice");
        setField(r, "createdAt", Instant.now());

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ReservationResponse res = reservationService.expireReservation(resId, TestActors.ADMIN);
        assertThat(res.status()).isEqualTo(ReservationStatus.EXPIRED);
    }

    @Test
    void cancelReservation_fromReservedAndActive_success() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "expectedAttendees", 20);
        setField(r, "createdBy", "Alice");
        setField(r, "createdAt", Instant.now());

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        ReservationResponse res = reservationService.cancelReservation(resId, TestActors.ADMIN);
        assertThat(res.status()).isEqualTo(ReservationStatus.CANCELLED);

        // Cancel from ACTIVE
        setField(r, "status", ReservationStatus.ACTIVE);
        res = reservationService.cancelReservation(resId, TestActors.ADMIN);
        assertThat(res.status()).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void cancelReservation_terminalState_throwsConflict() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "status", ReservationStatus.CANCELLED);

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> reservationService.cancelReservation(resId, TestActors.ADMIN))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void expireUnattendedReservations_transitionsOverdueToExpired() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "startTime", fixedNow.minus(Duration.ofMinutes(6)));
        setField(r, "endTime", fixedNow.plus(Duration.ofMinutes(30)));
        setField(r, "createdAt", fixedNow.minus(Duration.ofHours(1)));

        when(reservationRepository.findUnattendedReservationsForExpiration(
                eq(ReservationStatus.RESERVED),
                eq(fixedNow.minus(Duration.ofMinutes(5))),
                eq(fixedNow)))
                .thenReturn(List.of(r));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(i -> i.getArgument(0));

        int expiredCount = reservationService.expireUnattendedReservations();

        assertThat(expiredCount).isEqualTo(1);
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(r.getUpdatedAt()).isNotNull();
    }

    @Test
    void activateReservation_rejectsWhenAlreadyExpired() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "status", ReservationStatus.EXPIRED);

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> reservationService.activateReservation(resId, TestActors.ADMIN))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("EXPIRED");
    }

    @Test
    void activateReservation_rejectsWhenEndTimeHasElapsed() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "status", ReservationStatus.RESERVED);
        setField(r, "startTime", fixedNow.minus(Duration.ofMinutes(15)));
        setField(r, "endTime", fixedNow.minus(Duration.ofMinutes(1)));

        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));

        assertThatThrownBy(() -> reservationService.activateReservation(resId, TestActors.ADMIN))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("vorbei");
    }

    @Test
    void completeOverdueActiveReservations_transitionsActiveToCompleted() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = new Reservation();
        setField(r, "id", resId);
        setField(r, "room", activeRoom);
        setField(r, "status", ReservationStatus.ACTIVE);
        setField(r, "startTime", fixedNow.minus(Duration.ofHours(2)));
        setField(r, "endTime", fixedNow.minus(Duration.ofMinutes(10)));
        setField(r, "createdAt", fixedNow.minus(Duration.ofHours(3)));

        when(reservationRepository.findByStatusAndEndTimeLessThanEqual(
                eq(ReservationStatus.ACTIVE),
                eq(fixedNow)))
                .thenReturn(List.of(r));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(i -> i.getArgument(0));

        int completedCount = reservationService.completeOverdueActiveReservations();

        assertThat(completedCount).isEqualTo(1);
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(r.getUpdatedAt()).isNotNull();
    }

    @Test
    void sweepOverdueReservations_sweepsBothUnattendedAndActive() throws Exception {
        when(reservationRepository.findUnattendedReservationsForExpiration(any(), any(), any()))
                .thenReturn(List.of());
        when(reservationRepository.findByStatusAndEndTimeLessThanEqual(any(), any()))
                .thenReturn(List.of());

        ReservationSweepResponse response = reservationService.sweepOverdueReservations();

        assertThat(response.expiredCount()).isEqualTo(0);
        assertThat(response.completedCount()).isEqualTo(0);
    }

    @Test
    void expireUnattendedReservations_boundaryExactCutoff() {
        // Cutoff calculated as clock.instant().minus(CHECK_IN_GRACE_PERIOD)
        // For a booking starting at fixedNow - 5m, cutoff is exactly startTime.
        // The repository is queried with graceCutoff = fixedNow - 5m.
        // We verify that the exact boundary passes the expected cutoff timestamp to repository.
        reservationService.expireUnattendedReservations();

        Instant expectedCutoff = fixedNow.minus(Duration.ofMinutes(5));
        org.mockito.Mockito.verify(reservationRepository).findUnattendedReservationsForExpiration(
                eq(ReservationStatus.RESERVED),
                eq(expectedCutoff),
                eq(fixedNow));
    }

    @Test
    void expireUnattendedReservations_handlesOptimisticLockFailureGracefully() throws Exception {
        UUID resId1 = UUID.randomUUID();
        Reservation r1 = new Reservation();
        setField(r1, "id", resId1);
        setField(r1, "room", activeRoom);
        setField(r1, "status", ReservationStatus.RESERVED);

        UUID resId2 = UUID.randomUUID();
        Reservation r2 = new Reservation();
        setField(r2, "id", resId2);
        setField(r2, "room", activeRoom);
        setField(r2, "status", ReservationStatus.RESERVED);

        when(reservationRepository.findUnattendedReservationsForExpiration(any(), any(), any()))
                .thenReturn(List.of(r1, r2));

        // First reservation throws optimistic lock conflict (e.g. concurrent activation), second succeeds
        when(reservationRepository.save(r1)).thenThrow(new OptimisticLockingFailureException("concurrent update"));
        when(reservationRepository.save(r2)).thenReturn(r2);

        int count = reservationService.expireUnattendedReservations();

        assertThat(count).isEqualTo(1);
        assertThat(r2.getStatus()).isEqualTo(ReservationStatus.EXPIRED);
    }

    // ---- Feature 013: ownership (FR-019 – FR-025) ----

    private Reservation ownedReservation(UUID id, UUID ownerId, ReservationStatus status) throws Exception {
        Reservation r = new Reservation();
        setField(r, "id", id);
        setField(r, "createdAt", fixedNow);
        r.setRoom(activeRoom);
        r.setSeatingArrangement(seatingArrangement);
        r.setStartTime(fixedNow.plus(1, ChronoUnit.HOURS));
        r.setEndTime(fixedNow.plus(2, ChronoUnit.HOURS));
        r.setStatus(status);
        r.setExpectedAttendees(10);
        r.setNote("private");
        r.setCreatedBy("Same Name");
        r.setCreatedByUserId(ownerId);
        r.setReservedFor("Someone");
        return r;
    }

    @Test
    void everyReservationActionIsRefusedAsNotFoundForAnotherUser() throws Exception {
        UUID resId = UUID.randomUUID();
        Reservation r = ownedReservation(resId, UUID.randomUUID(), ReservationStatus.RESERVED);
        when(reservationRepository.findById(resId)).thenReturn(Optional.of(r));
        var stranger = new at.mci.igp.raumlotse.dto.Actor(UUID.randomUUID(), false);

        assertThatThrownBy(() -> reservationService.getReservation(resId, stranger))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reservationService.updateReservationMetadata(resId,
                new at.mci.igp.raumlotse.dto.ReservationUpdateRequest(5, "x"), stranger))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reservationService.activateReservation(resId, stranger))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reservationService.completeReservation(resId, stranger))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reservationService.expireReservation(resId, stranger))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> reservationService.cancelReservation(resId, stranger))
                .isInstanceOf(NotFoundException.class);

        assertThat(r.getStatus()).isEqualTo(ReservationStatus.RESERVED);
        assertThat(r.getNote()).isEqualTo("private");
        verify(reservationRepository, never()).save(any());
    }

    @Test
    void ownerAndAdministratorMayCancel() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        when(reservationRepository.findById(first))
                .thenReturn(Optional.of(ownedReservation(first, ownerId, ReservationStatus.RESERVED)));
        when(reservationRepository.findById(second))
                .thenReturn(Optional.of(ownedReservation(second, ownerId, ReservationStatus.RESERVED)));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(i -> i.getArgument(0));

        var byOwner = reservationService.cancelReservation(first, new at.mci.igp.raumlotse.dto.Actor(ownerId, false));
        var byAdmin = reservationService.cancelReservation(second, TestActors.ADMIN);

        assertThat(byOwner.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(byOwner.ownedByMe()).isTrue();
        assertThat(byAdmin.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(byAdmin.ownedByMe()).isFalse();
    }

    @Test
    void roomScheduleHidesPersonalDetailsOfOtherUsersReservations() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID mine = UUID.randomUUID();
        UUID theirs = UUID.randomUUID();
        when(roomRepository.findById(roomId)).thenReturn(Optional.of(activeRoom));
        when(reservationRepository.findByRoomIdOrderByStartTimeAsc(roomId)).thenReturn(List.of(
                ownedReservation(mine, ownerId, ReservationStatus.RESERVED),
                ownedReservation(theirs, UUID.randomUUID(), ReservationStatus.RESERVED)));

        var list = reservationService.getReservationsForRoom(roomId, null, null,
                new at.mci.igp.raumlotse.dto.Actor(ownerId, false));

        assertThat(list.get(0).ownedByMe()).isTrue();
        assertThat(list.get(0).note()).isEqualTo("private");
        assertThat(list.get(1).ownedByMe()).isFalse();
        assertThat(list.get(1).note()).isNull();
        assertThat(list.get(1).reservedFor()).isNull();
        assertThat(list.get(1).createdBy()).isNull();
        assertThat(list.get(1).startTime()).isEqualTo(fixedNow.plus(1, ChronoUnit.HOURS));
    }

    @Test
    void myUpcomingReservationsAreSelectedByOwnerIdentity() throws Exception {
        UUID ownerId = UUID.randomUUID();
        var statuses = List.of(ReservationStatus.RESERVED, ReservationStatus.ACTIVE);
        when(reservationRepository.findTop10ByCreatedByUserIdAndStatusInAndEndTimeGreaterThanOrderByStartTimeAsc(
                ownerId, statuses, fixedNow))
                .thenReturn(List.of(ownedReservation(UUID.randomUUID(), ownerId, ReservationStatus.RESERVED)));

        var list = reservationService.getMyUpcomingReservations(ownerId);

        assertThat(list).hasSize(1);
        assertThat(list.get(0).ownedByMe()).isTrue();
        assertThat(reservationService.getMyUpcomingReservations(null)).isEmpty();
    }

    @Test
    void createdReservationRecordsTheCreatorIdentity() {
        Instant start = fixedNow.plus(1, ChronoUnit.DAYS);
        ReservationCreateRequest request = new ReservationCreateRequest(
                start, start.plus(1, ChronoUnit.HOURS), seatingArrangementId, 5, List.of(), null, "Guest", "Testveranstaltung");
        var creator = new at.mci.igp.raumlotse.dto.AuthenticatedUser(UUID.randomUUID(), "Verified Name");
        when(roomRepository.findByIdForUpdate(roomId)).thenReturn(Optional.of(activeRoom));
        when(reservationRepository.findConflictingReservations(any(), any(), any())).thenReturn(List.of());
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(invocation -> {
            Reservation r = invocation.getArgument(0);
            setField(r, "id", UUID.randomUUID());
            setField(r, "createdAt", fixedNow);
            return r;
        });

        var response = reservationService.createReservation(roomId, request, creator);

        assertThat(response.ownedByMe()).isTrue();
        assertThat(response.createdBy()).isEqualTo("Verified Name");
        org.mockito.ArgumentCaptor<Reservation> saved = org.mockito.ArgumentCaptor.forClass(Reservation.class);
        verify(reservationRepository).save(saved.capture());
        assertThat(saved.getValue().getCreatedByUserId()).isEqualTo(creator.userId());
    }

    private Reservation reservationWithStatus(ReservationStatus status) throws Exception {
        Reservation r = new Reservation();
        setField(r, "id", UUID.randomUUID());
        setField(r, "room", activeRoom);
        setField(r, "seatingArrangement", seatingArrangement);
        setField(r, "status", status);
        setField(r, "createdBy", "Alice");
        setField(r, "createdAt", Instant.now());
        setField(r, "startTime", fixedNow.minus(Duration.ofHours(1)));
        setField(r, "endTime", fixedNow);
        return r;
    }

    @Test
    void completingOrCancellingAnActiveBookingReleasesTheRoom() throws Exception {
        Reservation completed = reservationWithStatus(ReservationStatus.ACTIVE);
        Reservation cancelled = reservationWithStatus(ReservationStatus.ACTIVE);
        when(reservationRepository.findById(completed.getId())).thenReturn(Optional.of(completed));
        when(reservationRepository.findById(cancelled.getId())).thenReturn(Optional.of(cancelled));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        reservationService.completeReservation(completed.getId(), TestActors.ADMIN);
        reservationService.cancelReservation(cancelled.getId(), TestActors.ADMIN);

        verify(roomAutomation).release(completed);
        verify(roomAutomation).release(cancelled);
    }

    @Test
    void cancellingABookingThatWasNeverInUseDoesNotTouchTheRoom() throws Exception {
        Reservation reserved = reservationWithStatus(ReservationStatus.RESERVED);
        when(reservationRepository.findById(reserved.getId())).thenReturn(Optional.of(reserved));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        reservationService.cancelReservation(reserved.getId(), TestActors.ADMIN);

        verify(roomAutomation, never()).release(any());
    }

    @Test
    void sweepReleasesEveryCompletedRoomEvenIfOneReleaseFails() throws Exception {
        Reservation first = reservationWithStatus(ReservationStatus.ACTIVE);
        Reservation second = reservationWithStatus(ReservationStatus.ACTIVE);
        when(reservationRepository.findByStatusAndEndTimeLessThanEqual(ReservationStatus.ACTIVE, fixedNow))
                .thenReturn(List.of(first, second));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        when(roomAutomation.release(first)).thenThrow(new IllegalStateException("device store down"));

        int completed = reservationService.completeOverdueActiveReservations();

        assertThat(completed).isEqualTo(2);
        assertThat(first.getStatus()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(second.getStatus()).isEqualTo(ReservationStatus.COMPLETED);
        verify(roomAutomation).release(second);
    }

    @Test
    void expiringUnattendedBookingsNeverTouchesTheRoom() throws Exception {
        Reservation unattended = reservationWithStatus(ReservationStatus.RESERVED);
        when(reservationRepository.findUnattendedReservationsForExpiration(eq(ReservationStatus.RESERVED), any(), any()))
                .thenReturn(List.of(unattended));
        when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));

        reservationService.expireUnattendedReservations();

        verify(roomAutomation, never()).release(any());
    }

    private Reservation reservedStartingAt(Instant start) throws Exception {
        Reservation r = reservationWithStatus(ReservationStatus.RESERVED);
        setField(r, "startTime", start);
        setField(r, "endTime", start.plus(Duration.ofHours(1)));
        when(reservationRepository.findById(r.getId())).thenReturn(Optional.of(r));
        org.mockito.Mockito.lenient().when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        return r;
    }

    @Test
    void manualCheckInIsPossibleTenMinutesBeforeTheStart() throws Exception {
        Reservation r = reservedStartingAt(fixedNow.plus(Duration.ofMinutes(10)));

        ReservationResponse res = reservationService.activateReservation(r.getId(), TestActors.ADMIN);

        assertThat(res.status()).isEqualTo(ReservationStatus.ACTIVE);
    }

    @Test
    void manualCheckInMoreThanTenMinutesEarlyIsRejected() throws Exception {
        Reservation r = reservedStartingAt(fixedNow.plus(Duration.ofMinutes(11)));

        assertThatThrownBy(() -> reservationService.activateReservation(r.getId(), TestActors.ADMIN))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("ab");
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.RESERVED);
        verify(roomAutomation, never()).prepare(any());
    }

    @Test
    void manualEarlyCheckInIsRejectedWhileTheRoomIsStillOccupied() throws Exception {
        Reservation r = reservedStartingAt(fixedNow.plus(Duration.ofMinutes(5)));
        Reservation ongoing = reservationWithStatus(ReservationStatus.ACTIVE);
        setField(ongoing, "endTime", fixedNow.plus(Duration.ofMinutes(5)));
        when(reservationRepository.findCovering(roomId, fixedNow)).thenReturn(List.of(ongoing));

        assertThatThrownBy(() -> reservationService.activateReservation(r.getId(), TestActors.ADMIN))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("noch belegt");
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.RESERVED);
    }

    @Test
    void manualCheckInAfterTheGracePeriodIsRejected() throws Exception {
        Reservation r = reservedStartingAt(fixedNow.minus(Duration.ofMinutes(6)));

        assertThatThrownBy(() -> reservationService.activateReservation(r.getId(), TestActors.ADMIN))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void manualCheckInFollowsTheAdministratorsSettings() throws Exception {
        when(checkInSettings.current()).thenReturn(new CheckInPolicy(Duration.ZERO, Duration.ofMinutes(15)));
        Reservation early = reservedStartingAt(fixedNow.plus(Duration.ofMinutes(1)));
        assertThatThrownBy(() -> reservationService.activateReservation(early.getId(), TestActors.ADMIN))
                .isInstanceOf(ConflictException.class);

        Reservation late = reservedStartingAt(fixedNow.minus(Duration.ofMinutes(14)));
        assertThat(reservationService.activateReservation(late.getId(), TestActors.ADMIN).status())
                .isEqualTo(ReservationStatus.ACTIVE);
    }

    @Test
    void expirySweepUsesTheConfiguredGracePeriod() {
        when(checkInSettings.current()).thenReturn(new CheckInPolicy(Duration.ofMinutes(10), Duration.ofMinutes(15)));
        when(reservationRepository.findUnattendedReservationsForExpiration(any(), any(), any())).thenReturn(List.of());

        reservationService.expireUnattendedReservations();

        verify(reservationRepository).findUnattendedReservationsForExpiration(
                ReservationStatus.RESERVED, fixedNow.minus(Duration.ofMinutes(15)), fixedNow);
    }
}
