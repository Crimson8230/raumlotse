package at.mci.igp.raumlotse.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import at.mci.igp.raumlotse.domain.DisplayToken;
import at.mci.igp.raumlotse.repository.DisplayTokenRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DisplayTokenServiceTest {

    @Mock
    DisplayTokenRepository repository;

    private final List<DisplayToken> store = new ArrayList<>();
    private MutableClock clock;
    private DisplayTokenService service;
    private final UUID room = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();

    static class MutableClock extends Clock {
        Instant now = Instant.parse("2026-12-03T10:00:00Z");
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @BeforeEach
    void setUp() {
        clock = new MutableClock();
        service = new DisplayTokenService(repository, clock);
        lenient().when(repository.save(any(DisplayToken.class))).thenAnswer(i -> {
            DisplayToken t = i.getArgument(0);
            if (!store.contains(t)) store.add(t);
            return t;
        });
        lenient().when(repository.saveAndFlush(any(DisplayToken.class))).thenAnswer(i -> repository.save(i.getArgument(0)));
        lenient().when(repository.findByRoomIdAndRevokedAtIsNull(any())).thenAnswer(i ->
                store.stream().filter(t -> t.getRoomId().equals(i.getArgument(0)) && t.isActive()).findFirst());
        lenient().when(repository.findByTokenHashAndRevokedAtIsNull(any())).thenAnswer(i ->
                store.stream().filter(t -> t.getTokenHash().equals(i.getArgument(0)) && t.isActive()).findFirst());
    }

    @Test
    void secretIsLongUrlSafeAndOnlyItsHashIsStored() {
        String secret = service.createOrRotate(room, admin).secret();
        assertThat(secret).matches("[A-Za-z0-9_-]{43}");
        assertThat(store).hasSize(1);
        assertThat(store.get(0).getTokenHash()).isEqualTo(DisplayTokenService.hash(secret)).hasSize(64).doesNotContain(secret);
        assertThat(store.get(0).toString()).doesNotContain(secret).doesNotContain(store.get(0).getTokenHash());
    }

    @Test
    void verifyFindsTheRoomOfAnActiveTokenOnly() {
        String secret = service.createOrRotate(room, admin).secret();
        assertThat(service.verify(secret)).contains(room);
        assertThat(service.verify("falsch")).isEmpty();
        assertThat(service.verify("")).isEmpty();
        assertThat(service.verify(null)).isEmpty();
    }

    @Test
    void rotateRevokesTheOldTokenAtOnce() {
        String first = service.createOrRotate(room, admin).secret();
        String second = service.createOrRotate(room, admin).secret();
        assertThat(second).isNotEqualTo(first);
        assertThat(service.verify(first)).isEmpty();
        assertThat(service.verify(second)).contains(room);
    }

    @Test
    void revokeStopsTheTokenAndEnsureActiveCreatesANewOne() {
        String secret = service.createOrRotate(room, admin).secret();
        service.revoke(room);
        assertThat(service.verify(secret)).isEmpty();
        assertThat(service.status(room)).isEmpty();
        service.ensureActive(room, admin);
        assertThat(service.status(room)).isPresent();
    }

    @Test
    void ensureActiveKeepsAnExistingToken() {
        String secret = service.createOrRotate(room, admin).secret();
        service.ensureActive(room, admin);
        assertThat(store).hasSize(1);
        assertThat(service.verify(secret)).contains(room);
    }

    @Test
    void lastUsedIsUpdatedAtMostOncePerMinute() {
        String secret = service.createOrRotate(room, admin).secret();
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
    void roomHasActiveTokenReflectsState() {
        assertThat(service.status(room)).isEmpty();
        when(repository.findByRoomIdAndRevokedAtIsNull(room)).thenReturn(Optional.empty());
        assertThat(service.status(room)).isEmpty();
    }
}
