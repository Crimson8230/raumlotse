package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import at.mci.igp.raumlotse.dto.DoorSignResponse;
import at.mci.igp.raumlotse.dto.NeighborEntryResponse;
import at.mci.igp.raumlotse.dto.NeighborsResponse;
import at.mci.igp.raumlotse.service.DoorSignService;
import at.mci.igp.raumlotse.service.RoutingService;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Feature 026: door-sign data of one room at a fixed moment (2026-12-03 10:00 Berlin = 09:00Z). */
class DoorSignServiceTest extends MapIntegrationSupport {

    private static final Instant NOW = Instant.parse("2026-12-03T09:00:00Z");

    @Autowired
    DoorSignService service;
    @Autowired
    ObjectMapper json;
    @MockitoBean
    RoutingService routing;

    private UUID arrangementOf(UUID room) {
        var existing = db.queryForList("select id from seating_arrangement where room_id=?", UUID.class, room);
        if (!existing.isEmpty()) return existing.get(0);
        UUID id = UUID.randomUUID();
        db.update("insert into seating_arrangement(id,room_id,name,max_capacity) values (?,?,?,?)", id, room, "Theater", 30);
        return id;
    }

    private void reservation(UUID room, String start, String end, String status, String title) {
        db.update("""
                insert into reservation(id,room_id,seating_arrangement_id,start_time,end_time,status,expected_attendees,
                    reserved_for,created_by,note,event_title)
                values (?,?,?,?,?,?,5,'Maria Muster','Maria Muster','geheime Notiz',?)""",
                UUID.randomUUID(), room, arrangementOf(room), java.sql.Timestamp.from(Instant.parse(start)),
                java.sql.Timestamp.from(Instant.parse(end)), status, title);
    }

    private NeighborsResponse neighbors(UUID left, UUID right) {
        return new NeighborsResponse(roomEg, true, null, List.of(
                new NeighborEntryResponse("LEFT", "ROOM", left, null, "R-L", null, 4, 5, "AVAILABLE"),
                new NeighborEntryResponse("STRAIGHT", "ROOM", UUID.randomUUID(), null, "R-S", null, 8, 9, "AVAILABLE"),
                new NeighborEntryResponse("RIGHT", "ROOM", right, null, "R-R", null, 4, 5, "AVAILABLE")));
    }

    private DoorSignResponse build() {
        UUID left = room("R-L", floorEg);
        UUID right = room("R-R", floorEg);
        reservation(roomEg, "2026-12-03T08:30:00Z", "2026-12-03T10:30:00Z", "RESERVED", "Statistik I, Übung");
        reservation(roomEg, "2026-12-03T12:00:00Z", "2026-12-03T13:00:00Z", "RESERVED", "Seminar B");
        reservation(roomEg, "2026-12-03T13:30:00Z", "2026-12-03T14:30:00Z", "CANCELLED", "Abgesagt");
        reservation(roomOg, "2026-12-03T08:30:00Z", "2026-12-03T10:30:00Z", "RESERVED", "Anderer Raum");
        reservation(left, "2026-12-03T08:00:00Z", "2026-12-03T09:30:00Z", "RESERVED", "Nachbar links");
        reservation(right, "2026-12-03T11:00:00Z", "2026-12-03T12:00:00Z", "RESERVED", "Nachbar rechts später");
        when(routing.neighbors(any())).thenReturn(neighbors(left, right));
        return service.build(roomEg, NOW);
    }

    @Test
    void carriesLocationCurrentAndNextEventWithTitlesOnly() {
        DoorSignResponse sign = build();
        assertThat(sign.house()).isEqualTo("Haus A");
        assertThat(sign.floor()).isEqualTo("EG");
        assertThat(sign.room().name()).isEqualTo("R-EG");
        assertThat(sign.current().title()).isEqualTo("Statistik I, Übung");
        assertThat(sign.current().start()).isEqualTo(Instant.parse("2026-12-03T08:30:00Z"));
        assertThat(sign.current().end()).isEqualTo(Instant.parse("2026-12-03T10:30:00Z"));
        assertThat(sign.next().title()).isEqualTo("Seminar B");
        assertThat(sign.next().start()).isEqualTo(Instant.parse("2026-12-03T12:00:00Z"));
        assertThat(sign.nextChangeAt()).isEqualTo(Instant.parse("2026-12-03T10:30:00Z"));
    }

    @Test
    void dayStripListsBusyPeriodsOfTheDayWithoutCancelledOnes() {
        DoorSignResponse sign = build();
        assertThat(sign.day()).extracting(DoorSignResponse.Busy::start, DoorSignResponse.Busy::end).containsExactly(
                org.assertj.core.groups.Tuple.tuple(Instant.parse("2026-12-03T08:30:00Z"), Instant.parse("2026-12-03T10:30:00Z")),
                org.assertj.core.groups.Tuple.tuple(Instant.parse("2026-12-03T12:00:00Z"), Instant.parse("2026-12-03T13:00:00Z")));
    }

    @Test
    void dayStripIsClippedToTheVisibleHours() {
        UUID room = roomEg;
        reservation(room, "2026-12-03T05:00:00Z", "2026-12-03T07:30:00Z", "RESERVED", "Früh");
        reservation(room, "2026-12-03T18:30:00Z", "2026-12-03T21:00:00Z", "RESERVED", "Spät");
        when(routing.neighbors(any())).thenReturn(new NeighborsResponse(room, true, null, List.of()));
        DoorSignResponse sign = service.build(room, NOW);
        assertThat(sign.day().get(0).start()).isEqualTo(Instant.parse("2026-12-03T07:00:00Z"));
        assertThat(sign.day().get(sign.day().size() - 1).end()).isEqualTo(Instant.parse("2026-12-03T19:00:00Z"));
    }

    @Test
    void neighborsLeftAndRightWithStatusAndTitle() {
        DoorSignResponse sign = build();
        assertThat(sign.neighbors().left().name()).isEqualTo("R-L");
        assertThat(sign.neighbors().left().status()).isEqualTo("RESERVED");
        assertThat(sign.neighbors().left().eventTitle()).isEqualTo("Nachbar links");
        assertThat(sign.neighbors().right().name()).isEqualTo("R-R");
        assertThat(sign.neighbors().right().status()).isEqualTo("AVAILABLE");
        assertThat(sign.neighbors().right().eventTitle()).isEqualTo("Nachbar rechts später");
    }

    @Test
    void noNeighborsGivesEmptySides() {
        build();
        when(routing.neighbors(any())).thenReturn(new NeighborsResponse(roomEg, false, "kein Plan", List.of()));
        DoorSignResponse sign = service.build(roomEg, NOW);
        assertThat(sign.neighbors().left()).isNull();
        assertThat(sign.neighbors().right()).isNull();
    }

    @Test
    void noPersonalDataAndNoClockInTheFeed() throws Exception {
        String text = json.writeValueAsString(build());
        assertThat(text).doesNotContain("Maria", "Muster", "geheim", "createdBy", "reservedFor", "note", "expectedAttendees", "generatedAt", "now");
    }

    @Test
    void shortCheckInLinkFitsTheQrCode() {
        DoorSignResponse sign = build();
        assertThat(sign.checkInUrl()).matches("http://localhost:8080/api/c/[A-Za-z0-9]{6}").hasSizeLessThanOrEqualTo(45);
        assertThat(service.build(roomEg, NOW).checkInUrl()).isEqualTo(sign.checkInUrl());
    }

    @Test
    void roomWithoutEventsIsFree() {
        when(routing.neighbors(any())).thenReturn(new NeighborsResponse(roomOg, true, null, List.of()));
        DoorSignResponse sign = service.build(roomOg, NOW);
        assertThat(sign.current()).isNull();
        assertThat(sign.next()).isNull();
        assertThat(sign.day()).isEmpty();
        assertThat(sign.nextChangeAt()).isNull();
    }

    @Test
    void currentEventWithoutTitleHasNullTitle() {
        reservation(roomOg, "2026-12-03T08:30:00Z", "2026-12-03T10:30:00Z", "RESERVED", null);
        when(routing.neighbors(any())).thenReturn(new NeighborsResponse(roomOg, true, null, List.of()));
        assertThat(service.build(roomOg, NOW).current().title()).isNull();
    }
}
