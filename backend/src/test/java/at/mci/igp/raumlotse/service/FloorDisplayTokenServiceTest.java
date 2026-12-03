package at.mci.igp.raumlotse.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

import at.mci.igp.raumlotse.domain.FloorDisplayToken;
import at.mci.igp.raumlotse.repository.FloorDisplayTokenRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** Feature 027: floor display tokens are per display, hash-only, shown once, and never usable for room tokens. */
@ExtendWith(MockitoExtension.class)
class FloorDisplayTokenServiceTest {

    @Mock
    FloorDisplayTokenRepository repository;

    private final List<FloorDisplayToken> store = new ArrayList<>();
    private DisplayTokenServiceTest.MutableClock clock;
    private FloorDisplayTokenService service;
    private final UUID display = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        clock = new DisplayTokenServiceTest.MutableClock();
        service = new FloorDisplayTokenService(repository, clock);
        lenient().when(repository.save(any(FloorDisplayToken.class))).thenAnswer(i -> {
            FloorDisplayToken t = i.getArgument(0);
            if (!store.contains(t)) store.add(t);
            return t;
        });
        lenient().when(repository.saveAndFlush(any(FloorDisplayToken.class))).thenAnswer(i -> repository.save(i.getArgument(0)));
        lenient().when(repository.findByFloorDisplayIdAndRevokedAtIsNull(any())).thenAnswer(i ->
                store.stream().filter(t -> t.getFloorDisplayId().equals(i.getArgument(0)) && t.isActive()).findFirst());
        lenient().when(repository.findByTokenHashAndRevokedAtIsNull(any())).thenAnswer(i ->
                store.stream().filter(t -> t.getTokenHash().equals(i.getArgument(0)) && t.isActive()).findFirst());
    }

    @Test
    void secretIsLongUrlSafeAndOnlyItsHashIsStored() {
        String secret = service.createOrRotate(display, admin).secret();
        assertThat(secret).matches("[A-Za-z0-9_-]{43}");
        assertThat(store).hasSize(1);
        assertThat(store.get(0).getTokenHash()).isEqualTo(DisplayTokenService.hash(secret)).hasSize(64).doesNotContain(secret);
        assertThat(store.get(0).toString()).doesNotContain(secret).doesNotContain(store.get(0).getTokenHash());
    }

    @Test
    void verifyFindsTheDisplayOfAnActiveTokenOnly() {
        String secret = service.createOrRotate(display, admin).secret();
        String otherSecret = service.createOrRotate(other, admin).secret();
        assertThat(service.verify(secret)).contains(display);
        assertThat(service.verify(otherSecret)).contains(other);
        assertThat(service.verify("falsch")).isEmpty();
        assertThat(service.verify("")).isEmpty();
        assertThat(service.verify(null)).isEmpty();
        assertThat(service.verify("x".repeat(201))).isEmpty();
    }

    @Test
    void rotateRevokesTheOldTokenAtOnce() {
        String first = service.createOrRotate(display, admin).secret();
        String second = service.createOrRotate(display, admin).secret();
        assertThat(second).isNotEqualTo(first);
        assertThat(service.verify(first)).isEmpty();
        assertThat(service.verify(second)).contains(display);
        assertThat(store).hasSize(2);
    }

    @Test
    void revokeStopsTheToken() {
        String secret = service.createOrRotate(display, admin).secret();
        service.revoke(display);
        assertThat(service.verify(secret)).isEmpty();
        assertThat(service.status(display)).isEmpty();
    }

    @Test
    void lastUsedIsUpdatedAtMostOncePerMinute() {
        String secret = service.createOrRotate(display, admin).secret();
        service.verify(secret);
        Instant first = store.get(0).getLastUsedAt();
        assertThat(first).isEqualTo(clock.now);
        clock.now = clock.now.plus(Duration.ofSeconds(30));
        service.verify(secret);
        assertThat(store.get(0).getLastUsedAt()).isEqualTo(first);
        clock.now = clock.now.plus(Duration.ofSeconds(40));
        service.verify(secret);
        assertThat(store.get(0).getLastUsedAt()).isEqualTo(clock.now);
    }

    @Test
    void createdToStringNeverContainsTheSecret() {
        var created = service.createOrRotate(display, admin);
        assertThat(created.toString()).doesNotContain(created.secret());
    }
}
