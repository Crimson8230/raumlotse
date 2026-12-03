package at.mci.igp.raumlotse.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import at.mci.igp.raumlotse.TestActors;
import at.mci.igp.raumlotse.domain.Building;
import at.mci.igp.raumlotse.domain.Floor;
import at.mci.igp.raumlotse.domain.Reservation;
import at.mci.igp.raumlotse.domain.ReservationStatus;
import at.mci.igp.raumlotse.domain.Room;
import at.mci.igp.raumlotse.domain.SeatingArrangement;
import at.mci.igp.raumlotse.dto.ReservationCreateRequest;
import at.mci.igp.raumlotse.dto.ReservationResponse;
import at.mci.igp.raumlotse.dto.ReservationUpdateRequest;
import at.mci.igp.raumlotse.repository.EquipmentTypeRepository;
import at.mci.igp.raumlotse.repository.ReservationRepository;
import at.mci.igp.raumlotse.repository.RoomRepository;
import at.mci.igp.raumlotse.repository.SeatingArrangementRepository;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Feature 022: the public event title of a reservation (rules of data-model.md). */
@ExtendWith(MockitoExtension.class)
class ReservationServiceEventTitleTest {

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

    private ReservationService service;
    private Room room;
    private SeatingArrangement seating;
    private UUID roomId;
    private UUID seatingId;
    private Instant now;

    @BeforeEach
    void setUp() throws Exception {
        now = Instant.parse("2026-09-23T10:10:00Z");
        service = new ReservationService(reservationRepository, roomRepository, seatingArrangementRepository,
                equipmentTypeRepository, Clock.fixed(now, ZoneOffset.UTC), roomAutomation, checkInSettings);
        lenient().when(checkInSettings.current()).thenReturn(CheckInPolicy.DEFAULT);
        lenient().when(roomAutomation.prepare(any())).thenReturn(new RoomAutomationService.AutomationResult(List.of()));
        lenient().when(roomAutomation.release(any())).thenReturn(new RoomAutomationService.AutomationResult(List.of()));
        roomId = UUID.randomUUID();
        seatingId = UUID.randomUUID();
        room = new Room("Room 101", new Floor(new Building("Main"), "1"));
        set(room, "id", roomId);
        seating = new SeatingArrangement("Theater", 40);
        set(seating, "id", seatingId);
        room.replaceSeatingArrangements(List.of(seating));
    }

    private static void set(Object target, String name, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(target, value);
    }

    // ---- create --------------------------------------------------------------------------------------------

    private ReservationCreateRequest createWith(String title) {
        Instant start = now.plus(1, ChronoUnit.DAYS);
        return new ReservationCreateRequest(start, start.plus(2, ChronoUnit.HOURS), seatingId, 10, List.of(), null,
                "Jane Doe", title);
    }

    private ReservationResponse create(String title) {
        ReservationCreateRequest request = createWith(title);
        when(roomRepository.findByIdForUpdate(roomId)).thenReturn(Optional.of(room));
        lenient().when(seatingArrangementRepository.findById(seatingId)).thenReturn(Optional.of(seating));
        when(reservationRepository.findConflictingReservations(any(), any(), any())).thenReturn(List.of());
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(i -> {
            Reservation r = i.getArgument(0);
            set(r, "id", UUID.randomUUID());
            set(r, "createdAt", Instant.now());
            return r;
        });
        return service.createReservation(roomId, request, TestActors.creatorOf(request));
    }

    @Test
    void createTrimsAndStoresTheTitle() {
        assertThat(create("  Statistik I, Übung  ").eventTitle()).isEqualTo("Statistik I, Übung");
    }

    @Test
    void createAccepts100CharactersAndKeepsMarkupLiterally() {
        assertThat(create("a".repeat(100)).eventTitle()).hasSize(100);
        assertThat(create("<b>x</b>").eventTitle()).isEqualTo("<b>x</b>");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\t"})
    void createRefusesMissingOrBlankTitle(String blank) {
        assertThatThrownBy(() -> service.createReservation(roomId, createWith(blank), TestActors.creatorOf(createWith(blank))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Veranstaltung");
    }

    @Test
    void createRefusesNullTitle() {
        assertThatThrownBy(() -> service.createReservation(roomId, createWith(null), TestActors.creatorOf(createWith(null))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Veranstaltung");
    }

    @Test
    void createRefusesMoreThan100Characters() {
        String tooLong = "a".repeat(101);
        assertThatThrownBy(() -> service.createReservation(roomId, createWith(tooLong), TestActors.creatorOf(createWith(tooLong))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("100");
    }

    @ParameterizedTest
    @ValueSource(strings = {"Zeile 1\nZeile 2", "Tab\there", "Null\u0000Zeichen"})
    void createRefusesControlCharacters(String title) {
        assertThatThrownBy(() -> service.createReservation(roomId, createWith(title), TestActors.creatorOf(createWith(title))))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Veranstaltung");
    }

    // ---- edit ----------------------------------------------------------------------------------------------

    private Reservation stored(String storedTitle, ReservationStatus status) throws Exception {
        Reservation r = new Reservation();
        set(r, "id", UUID.randomUUID());
        set(r, "room", room);
        set(r, "seatingArrangement", seating);
        set(r, "status", status);
        set(r, "expectedAttendees", 20);
        set(r, "createdBy", "Alice");
        set(r, "reservedFor", "Alice");
        set(r, "createdAt", Instant.now());
        set(r, "startTime", now.plus(1, ChronoUnit.DAYS));
        set(r, "endTime", now.plus(1, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS));
        r.setEventTitle(storedTitle);
        lenient().when(reservationRepository.findById(r.getId())).thenReturn(Optional.of(r));
        lenient().when(reservationRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        return r;
    }

    @Test
    void editReplacesTheTitle() throws Exception {
        Reservation r = stored("Alt", ReservationStatus.RESERVED);
        ReservationResponse out = service.updateReservationMetadata(r.getId(),
                new ReservationUpdateRequest(null, null, null, "  Neu  "), TestActors.ADMIN);
        assertThat(out.eventTitle()).isEqualTo("Neu");
    }

    @Test
    void editWithoutTitleKeepsTheStoredTitle() throws Exception {
        Reservation r = stored("Bleibt", ReservationStatus.RESERVED);
        ReservationResponse out = service.updateReservationMetadata(r.getId(),
                new ReservationUpdateRequest(25, null, null, null), TestActors.ADMIN);
        assertThat(out.eventTitle()).isEqualTo("Bleibt");
        assertThat(out.expectedAttendees()).isEqualTo(25);
    }

    @Test
    void editOfOldReservationWithoutTitleIsRefusedEvenForOtherData() throws Exception {
        Reservation r = stored(null, ReservationStatus.RESERVED);
        assertThatThrownBy(() -> service.updateReservationMetadata(r.getId(),
                new ReservationUpdateRequest(25, null, null, null), TestActors.ADMIN))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Veranstaltung");
        assertThat(r.getEventTitle()).isNull();
        assertThat(r.getExpectedAttendees()).isEqualTo(20);
    }

    @Test
    void editOfOldReservationSucceedsWhenATitleIsSupplied() throws Exception {
        Reservation r = stored(null, ReservationStatus.RESERVED);
        ReservationResponse out = service.updateReservationMetadata(r.getId(),
                new ReservationUpdateRequest(25, null, null, "Nachgetragen"), TestActors.ADMIN);
        assertThat(out.eventTitle()).isEqualTo("Nachgetragen");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void editCannotClearTheTitle(String blank) throws Exception {
        Reservation r = stored("Alt", ReservationStatus.RESERVED);
        assertThatThrownBy(() -> service.updateReservationMetadata(r.getId(),
                new ReservationUpdateRequest(null, null, null, blank), TestActors.ADMIN))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Veranstaltung");
        assertThat(r.getEventTitle()).isEqualTo("Alt");
    }

    @Test
    void editRefusesTooLongOrControlCharacterTitles() throws Exception {
        Reservation r = stored("Alt", ReservationStatus.RESERVED);
        assertThatThrownBy(() -> service.updateReservationMetadata(r.getId(),
                new ReservationUpdateRequest(null, null, null, "a".repeat(101)), TestActors.ADMIN))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.updateReservationMetadata(r.getId(),
                new ReservationUpdateRequest(null, null, null, "a\nb"), TestActors.ADMIN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---- status transitions never require a title ----------------------------------------------------------

    @Test
    void cancelAndCompleteWorkOnReservationsWithoutTitle() throws Exception {
        Reservation reserved = stored(null, ReservationStatus.RESERVED);
        assertThatCode(() -> service.cancelReservation(reserved.getId(), TestActors.ADMIN)).doesNotThrowAnyException();
        assertThat(reserved.getStatus()).isEqualTo(ReservationStatus.CANCELLED);

        Reservation active = stored(null, ReservationStatus.ACTIVE);
        assertThatCode(() -> service.completeReservation(active.getId(), TestActors.ADMIN)).doesNotThrowAnyException();
        assertThat(active.getStatus()).isEqualTo(ReservationStatus.COMPLETED);
    }
}
