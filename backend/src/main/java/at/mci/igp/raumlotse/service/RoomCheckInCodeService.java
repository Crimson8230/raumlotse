package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.Room;
import at.mci.igp.raumlotse.exception.NotFoundException;
import at.mci.igp.raumlotse.repository.RoomRepository;
import java.security.SecureRandom;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/** Short, random, unambiguous code per room for the check-in short link {@code /c/<code>} (feature 026). */
@Service
public class RoomCheckInCodeService {

    static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    static final int LENGTH = 6;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RoomRepository rooms;

    public RoomCheckInCodeService(RoomRepository rooms) {
        this.rooms = rooms;
    }

    /** The room's code; created on first use. */
    public String codeOf(UUID roomId) {
        for (int attempt = 0; attempt < 10; attempt++) {
            if (!rooms.existsById(roomId)) {
                throw new NotFoundException("Raum " + roomId + " nicht gefunden.");
            }
            String existing = rooms.findCheckInCode(roomId);
            if (existing != null) {
                return existing;
            }
            try {
                rooms.assignCheckInCode(roomId, randomCode());
            } catch (DataIntegrityViolationException collision) {
                // Another room has this code (or a concurrent request set one): try again with a fresh read.
            }
        }
        throw new IllegalStateException("Kein freier Check-in-Code für Raum " + roomId);
    }

    public Optional<UUID> roomOf(String code) {
        if (code == null || !code.matches("[A-Za-z0-9]{" + LENGTH + "}")) {
            return Optional.empty();
        }
        return rooms.findByCheckInCode(code).map(Room::getId);
    }

    static String randomCode() {
        StringBuilder sb = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
