package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Feature 022: the event title column is nullable (old reservations keep none) and limited to 100 characters. */
class ReservationEventTitleMigrationTest extends MapIntegrationSupport {

    @Test
    void columnIsNullableVarchar100() {
        var column = db.queryForMap("""
                select is_nullable, character_maximum_length, data_type from information_schema.columns
                where table_name = 'reservation' and column_name = 'event_title'""");
        assertThat(column.get("is_nullable")).isEqualTo("YES");
        assertThat(((Number) column.get("character_maximum_length")).intValue()).isEqualTo(100);
        assertThat(column.get("data_type")).isEqualTo("character varying");
    }

    private UUID insertReservation(String title) {
        UUID arrangement = UUID.randomUUID();
        db.update("insert into seating_arrangement(id,room_id,name,max_capacity) values (?,?,?,?)",
                arrangement, roomEg, "Theater", 30);
        UUID id = UUID.randomUUID();
        Instant start = Instant.now().plus(2, ChronoUnit.DAYS);
        db.update("""
                insert into reservation(id,room_id,seating_arrangement_id,start_time,end_time,status,expected_attendees,
                    reserved_for,created_by,event_title)
                values (?,?,?,?,?, 'RESERVED', 5, 'Gast', 'Gast', ?)""",
                id, roomEg, arrangement, java.sql.Timestamp.from(start), java.sql.Timestamp.from(start.plusSeconds(3600)),
                title);
        return id;
    }

    @Test
    void rowsWithoutTitleAreAllowedAndStayNull() {
        UUID id = insertReservation(null);
        assertThat(db.queryForObject("select event_title from reservation where id=?", String.class, id)).isNull();
    }

    @Test
    void hundredCharactersFitAndOneMoreIsRejectedByTheDatabase() {
        assertThat(insertReservation("a".repeat(100))).isNotNull();
        assertThatThrownBy(() -> insertReservation("a".repeat(101)))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }
}
