package at.mci.igp.raumlotse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** Feature 026: display tokens, display devices and the check-in short code. */
class DisplayMigrationTest extends MapIntegrationSupport {

    private final String hashA = "a".repeat(64);
    private final String hashB = "b".repeat(64);

    private void token(UUID room, String hash, boolean revoked) {
        db.update("insert into display_token(id,room_id,token_hash,created_at,revoked_at) values (?,?,?,now(),"
                + (revoked ? "now()" : "null") + ")", UUID.randomUUID(), room, hash);
    }

    @Test
    void onlyOneActiveTokenPerRoomButManyRevoked() {
        token(roomEg, hashA, true);
        token(roomEg, hashB, true);
        token(roomEg, "c".repeat(64), false);
        assertThatThrownBy(() -> token(roomEg, "d".repeat(64), false)).isInstanceOf(DataIntegrityViolationException.class);
        token(roomOg, "e".repeat(64), false);
    }

    @Test
    void tokenHashIsUnique() {
        token(roomEg, hashA, false);
        assertThatThrownBy(() -> token(roomOg, hashA, false)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deviceIdAndFriendlyIdAreUniqueAndRoomIsOptional() {
        db.update("insert into display_device(id,device_id,friendly_id,access_token_hash,created_at) values (?,?,?,?,now())",
                UUID.randomUUID(), "AA:BB:CC:DD:EE:FF", "A1B2C3", hashA);
        assertThatThrownBy(() -> db.update("insert into display_device(id,device_id,friendly_id,access_token_hash,created_at) values (?,?,?,?,now())",
                UUID.randomUUID(), "AA:BB:CC:DD:EE:FF", "ZZZZZZ", hashB)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("insert into display_device(id,device_id,friendly_id,access_token_hash,created_at) values (?,?,?,?,now())",
                UUID.randomUUID(), "11:22:33:44:55:66", "A1B2C3", hashB)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingTheRoomRemovesItsTokensAndUnpairsDevices() {
        token(roomEg, hashA, false);
        UUID device = UUID.randomUUID();
        db.update("insert into display_device(id,device_id,friendly_id,access_token_hash,room_id,created_at) values (?,?,?,?,?,now())",
                device, "AA:BB:CC:DD:EE:FF", "A1B2C3", hashB, roomEg);
        db.update("delete from room where id=?", roomEg);
        assertThat(db.queryForObject("select count(*) from display_token", Integer.class)).isZero();
        assertThat(db.queryForObject("select room_id from display_device where id=?", UUID.class, device)).isNull();
    }

    @Test
    void checkInCodeIsNullableAndUnique() {
        assertThat(db.queryForObject("select check_in_code from room where id=?", String.class, roomEg)).isNull();
        db.update("update room set check_in_code='AbC12xYz' where id=?", roomEg);
        assertThatThrownBy(() -> db.update("update room set check_in_code='AbC12xYz' where id=?", roomOg))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
