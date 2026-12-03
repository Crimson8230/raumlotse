package at.mci.igp.raumlotse.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

import at.mci.igp.raumlotse.domain.DisplayDevice;
import at.mci.igp.raumlotse.repository.DisplayDeviceRepository;
import java.math.BigDecimal;
import java.time.Clock;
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
class DisplayDeviceServiceTest {

    @Mock
    DisplayDeviceRepository repository;
    @Mock
    DisplayTokenService tokens;

    private final List<DisplayDevice> store = new ArrayList<>();
    private DisplayDeviceService service;
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        service = new DisplayDeviceService(repository, tokens, clock, 100);
        lenient().when(repository.save(any(DisplayDevice.class))).thenAnswer(i -> {
            DisplayDevice d = i.getArgument(0);
            if (!store.contains(d)) store.add(d);
            return d;
        });
        lenient().when(repository.findByDeviceId(any())).thenAnswer(i ->
                store.stream().filter(d -> d.getDeviceId().equals(i.getArgument(0))).findFirst());
        lenient().when(repository.findByFriendlyId(any())).thenAnswer(i ->
                store.stream().filter(d -> d.getFriendlyId().equals(i.getArgument(0))).findFirst());
        lenient().when(repository.existsByFriendlyId(any())).thenAnswer(i ->
                store.stream().anyMatch(d -> d.getFriendlyId().equals(i.getArgument(0))));
        lenient().when(repository.count()).thenAnswer(i -> (long) store.size());
    }

    @Test
    void registersByNormalizedDeviceIdWithFriendlyIdAndHashedAccessToken() {
        var registered = service.register("aa:bb:cc:dd:ee:ff");
        assertThat(registered.device().getDeviceId()).isEqualTo("AA:BB:CC:DD:EE:FF");
        assertThat(registered.device().getFriendlyId()).matches("[A-HJ-NP-Z2-9]{6}");
        assertThat(registered.accessToken()).matches("[A-Za-z0-9_-]{43}");
        assertThat(registered.device().getAccessTokenHash()).isEqualTo(DisplayTokenService.hash(registered.accessToken()));
        assertThat(registered.device().getRoomId()).isNull();
    }

    @Test
    void registeringAgainKeepsDeviceAndPairingButIssuesANewToken() {
        var first = service.register("AA:BB:CC:DD:EE:FF");
        UUID room = UUID.randomUUID();
        first.device().setRoomId(room);
        var second = service.register("AA:BB:CC:DD:EE:FF");
        assertThat(store).hasSize(1);
        assertThat(second.device().getFriendlyId()).isEqualTo(first.device().getFriendlyId());
        assertThat(second.device().getRoomId()).isEqualTo(room);
        assertThat(second.accessToken()).isNotEqualTo(first.accessToken());
        assertThat(service.authenticate("AA:BB:CC:DD:EE:FF", first.accessToken())).isEmpty();
        assertThat(service.authenticate("AA:BB:CC:DD:EE:FF", second.accessToken())).isPresent();
    }

    @Test
    void authenticationNeedsMatchingDeviceAndToken() {
        var registered = service.register("AA:BB:CC:DD:EE:FF");
        assertThat(service.authenticate("aa:bb:cc:dd:ee:ff", registered.accessToken())).isPresent();
        assertThat(service.authenticate("AA:BB:CC:DD:EE:FF", "falsch")).isEmpty();
        assertThat(service.authenticate("AA:BB:CC:DD:EE:00", registered.accessToken())).isEmpty();
        assertThat(service.authenticate(null, registered.accessToken())).isEmpty();
        assertThat(service.authenticate("AA:BB:CC:DD:EE:FF", null)).isEmpty();
    }

    @Test
    void rejectsMalformedDeviceIds() {
        assertThatThrownBy(() -> service.register("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.register("x".repeat(40))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.register("AA BB;DROP")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void telemetryIsStoredBoundedAndLogsAreTruncated() {
        var registered = service.register("AA:BB:CC:DD:EE:FF");
        service.touch(registered.device(), "3.97", "-61", "1.6.9");
        assertThat(registered.device().getBatteryVoltage()).isEqualByComparingTo(new BigDecimal("3.97"));
        assertThat(registered.device().getRssi()).isEqualTo(-61);
        assertThat(registered.device().getLastSeenAt()).isEqualTo(Instant.parse("2026-12-03T10:00:00Z"));
        service.touch(registered.device(), "kaputt", "abc", "x".repeat(100));
        assertThat(registered.device().getBatteryVoltage()).isEqualByComparingTo(new BigDecimal("3.97"));
        assertThat(registered.device().getFirmwareVersion()).hasSize(32);
        service.recordLog(registered.device(), "z".repeat(2000));
        assertThat(registered.device().getLastLog()).hasSize(500);
    }

    @Test
    void refusesNewDevicesBeyondTheConfiguredLimit() {
        var small = new DisplayDeviceService(repository, tokens, clock, 2);
        small.register("AA:BB:CC:DD:EE:01");
        small.register("AA:BB:CC:DD:EE:02");
        assertThatThrownBy(() -> small.register("AA:BB:CC:DD:EE:03")).isInstanceOf(DisplayDeviceService.LimitReachedException.class);
        assertThat(small.register("AA:BB:CC:DD:EE:01").device()).isNotNull();
    }

    @Test
    void pairingCreatesTheRoomsTokenAndUnpairingClearsTheRoom() {
        var registered = service.register("AA:BB:CC:DD:EE:FF");
        UUID room = UUID.randomUUID();
        UUID admin = UUID.randomUUID();
        Optional<DisplayDevice> paired = service.pair(registered.device().getFriendlyId(), room, admin);
        assertThat(paired).isPresent();
        assertThat(paired.get().getRoomId()).isEqualTo(room);
        org.mockito.Mockito.verify(tokens).ensureActive(room, admin);
        assertThat(service.unpair(registered.device().getFriendlyId())).isTrue();
        assertThat(registered.device().getRoomId()).isNull();
        assertThat(service.pair("ZZZZZZ", room, admin)).isEmpty();
    }
}
