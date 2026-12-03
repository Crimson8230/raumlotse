package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.DisplayToken;
import at.mci.igp.raumlotse.repository.DisplayTokenRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Display tokens (feature 026): a random 256-bit secret per room, shown once, stored only as SHA-256 hash.
 * A high-entropy random secret needs no slow password hash. The secret never appears in logs or {@code toString}.
 */
@Service
public class DisplayTokenService {

    public record Created(String secret, DisplayToken token) {
        @Override
        public String toString() {
            return "Created[token=" + token + "]";
        }
    }

    private static final Duration LAST_USED_RESOLUTION = Duration.ofMinutes(1);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final DisplayTokenRepository tokens;
    private final Clock clock;

    public DisplayTokenService(DisplayTokenRepository tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    public static String hash(String secret) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(secret.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newSecret() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Creates a token for the room; an active one is revoked first (rotation). The secret is returned only here. */
    @Transactional
    public Created createOrRotate(UUID roomId, UUID createdBy) {
        Instant now = clock.instant();
        tokens.findByRoomIdAndRevokedAtIsNull(roomId).ifPresent(old -> {
            old.revoke(now);
            tokens.saveAndFlush(old);
        });
        String secret = newSecret();
        DisplayToken token = tokens.saveAndFlush(new DisplayToken(roomId, hash(secret), now, createdBy));
        return new Created(secret, token);
    }

    /** Makes sure the room has an active token (used when pairing a device); an existing one stays untouched. */
    @Transactional
    public void ensureActive(UUID roomId, UUID createdBy) {
        if (tokens.findByRoomIdAndRevokedAtIsNull(roomId).isEmpty()) {
            createOrRotate(roomId, createdBy);
        }
    }

    @Transactional
    public void revoke(UUID roomId) {
        tokens.findByRoomIdAndRevokedAtIsNull(roomId).ifPresent(t -> {
            t.revoke(clock.instant());
            tokens.saveAndFlush(t);
        });
    }

    @Transactional(readOnly = true)
    public Optional<DisplayToken> status(UUID roomId) {
        return tokens.findByRoomIdAndRevokedAtIsNull(roomId);
    }

    @Transactional(readOnly = true)
    public boolean hasActiveToken(UUID roomId) {
        return tokens.findByRoomIdAndRevokedAtIsNull(roomId).isPresent();
    }

    /** The room a secret belongs to; empty for unknown or revoked secrets. */
    @Transactional
    public Optional<UUID> verify(String secret) {
        if (secret == null || secret.isBlank() || secret.length() > 200) {
            return Optional.empty();
        }
        return tokens.findByTokenHashAndRevokedAtIsNull(hash(secret.trim())).map(token -> {
            Instant now = clock.instant();
            if (token.getLastUsedAt() == null || Duration.between(token.getLastUsedAt(), now).compareTo(LAST_USED_RESOLUTION) >= 0) {
                token.markUsed(now);
                tokens.save(token);
            }
            return token.getRoomId();
        });
    }
}
