package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.FloorDisplayToken;
import at.mci.igp.raumlotse.repository.FloorDisplayTokenRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Floor display tokens (feature 027): a random 256-bit secret per display, shown once, stored only as SHA-256 hash.
 * Same scheme as {@link DisplayTokenService}, but a separate store: a room token can never open floor data and the
 * other way round. The secret never appears in logs or {@code toString}.
 */
@Service
public class FloorDisplayTokenService {

    public record Created(String secret, FloorDisplayToken token) {
        @Override
        public String toString() {
            return "Created[token=" + token + "]";
        }
    }

    private static final Duration LAST_USED_RESOLUTION = Duration.ofMinutes(1);

    private final FloorDisplayTokenRepository tokens;
    private final Clock clock;

    public FloorDisplayTokenService(FloorDisplayTokenRepository tokens, Clock clock) {
        this.tokens = tokens;
        this.clock = clock;
    }

    /** Creates a token for the display; an active one is revoked first (rotation). The secret is returned only here. */
    @Transactional
    public Created createOrRotate(UUID floorDisplayId, UUID createdBy) {
        Instant now = clock.instant();
        tokens.findByFloorDisplayIdAndRevokedAtIsNull(floorDisplayId).ifPresent(old -> {
            old.revoke(now);
            tokens.saveAndFlush(old);
        });
        String secret = DisplayTokenService.newSecret();
        FloorDisplayToken token = tokens.saveAndFlush(
                new FloorDisplayToken(floorDisplayId, DisplayTokenService.hash(secret), now, createdBy));
        return new Created(secret, token);
    }

    @Transactional
    public void revoke(UUID floorDisplayId) {
        tokens.findByFloorDisplayIdAndRevokedAtIsNull(floorDisplayId).ifPresent(t -> {
            t.revoke(clock.instant());
            tokens.saveAndFlush(t);
        });
    }

    @Transactional(readOnly = true)
    public Optional<FloorDisplayToken> status(UUID floorDisplayId) {
        return tokens.findByFloorDisplayIdAndRevokedAtIsNull(floorDisplayId);
    }

    /** The display a secret belongs to; empty for unknown or revoked secrets. */
    @Transactional
    public Optional<UUID> verify(String secret) {
        if (secret == null || secret.isBlank() || secret.length() > 200) {
            return Optional.empty();
        }
        return tokens.findByTokenHashAndRevokedAtIsNull(DisplayTokenService.hash(secret.trim())).map(token -> {
            Instant now = clock.instant();
            if (token.getLastUsedAt() == null
                    || Duration.between(token.getLastUsedAt(), now).compareTo(LAST_USED_RESOLUTION) >= 0) {
                token.markUsed(now);
                tokens.save(token);
            }
            return token.getFloorDisplayId();
        });
    }
}
