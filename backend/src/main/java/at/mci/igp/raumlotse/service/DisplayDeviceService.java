package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.domain.DisplayDevice;
import at.mci.igp.raumlotse.repository.DisplayDeviceRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * TRMNL devices (feature 026): registration on first contact (friendly ID + own access token, hash only), pairing
 * with a room by an administrator, telemetry. A device never gets a display token itself; it is bound to a room.
 */
@Service
public class DisplayDeviceService {

    public record Registered(DisplayDevice device, String accessToken) {
        @Override
        public String toString() {
            return "Registered[" + device + "]";
        }
    }

    public static class LimitReachedException extends RuntimeException {
        public LimitReachedException(String message) {
            super(message);
        }
    }

    private static final String FRIENDLY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final DisplayDeviceRepository devices;
    private final DisplayTokenService tokens;
    private final Clock clock;
    private final int maxDevices;

    @Autowired
    public DisplayDeviceService(DisplayDeviceRepository devices, DisplayTokenService tokens, Clock clock,
            @Value("${display.max-devices:100}") int maxDevices) {
        this.devices = devices;
        this.tokens = tokens;
        this.clock = clock;
        this.maxDevices = maxDevices;
    }

    static String normalize(String deviceId) {
        if (deviceId == null) {
            throw new IllegalArgumentException("Geräte-ID fehlt.");
        }
        String id = deviceId.trim().toUpperCase(Locale.ROOT);
        if (!id.matches("[0-9A-Z:.\\-]{6,32}")) {
            throw new IllegalArgumentException("Geräte-ID ungültig.");
        }
        return id;
    }

    private static String newAccessToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String newFriendlyId() {
        for (int attempt = 0; attempt < 50; attempt++) {
            StringBuilder sb = new StringBuilder(6);
            for (int i = 0; i < 6; i++) sb.append(FRIENDLY_ALPHABET.charAt(RANDOM.nextInt(FRIENDLY_ALPHABET.length())));
            if (!devices.existsByFriendlyId(sb.toString())) return sb.toString();
        }
        throw new IllegalStateException("Keine freie Kennung gefunden.");
    }

    /** Registers the device or, if known, issues a new access token (the device lost its credentials). */
    @Transactional
    public Registered register(String deviceId) {
        String id = normalize(deviceId);
        String token = newAccessToken();
        Optional<DisplayDevice> known = devices.findByDeviceId(id);
        if (known.isPresent()) {
            known.get().setAccessTokenHash(DisplayTokenService.hash(token));
            known.get().seen(clock.instant(), null, null, null);
            return new Registered(devices.save(known.get()), token);
        }
        if (devices.count() >= maxDevices) {
            throw new LimitReachedException("Maximale Anzahl Displays erreicht.");
        }
        DisplayDevice device = new DisplayDevice(id, newFriendlyId(), DisplayTokenService.hash(token), clock.instant());
        device.seen(clock.instant(), null, null, null);
        return new Registered(devices.save(device), token);
    }

    /** The device if the ID and its access token match; compares hashes in constant time. */
    @Transactional(readOnly = true)
    public Optional<DisplayDevice> authenticate(String deviceId, String accessToken) {
        if (deviceId == null || accessToken == null || accessToken.isBlank() || accessToken.length() > 200) {
            return Optional.empty();
        }
        String id;
        try {
            id = normalize(deviceId);
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
        byte[] given = DisplayTokenService.hash(accessToken.trim()).getBytes(StandardCharsets.UTF_8);
        return devices.findByDeviceId(id)
                .filter(d -> MessageDigest.isEqual(given, d.getAccessTokenHash().getBytes(StandardCharsets.UTF_8)));
    }

    /** Stores last contact and, if parseable, battery voltage, signal strength and firmware version. */
    @Transactional
    public void touch(DisplayDevice device, String batteryVoltage, String rssi, String firmware) {
        device.seen(clock.instant(), decimal(batteryVoltage), integer(rssi), firmware == null || firmware.isBlank() ? null : firmware.trim());
        devices.save(device);
    }

    @Transactional
    public void recordLog(DisplayDevice device, String body) {
        device.seen(clock.instant(), null, null, null);
        device.setLastLog(body);
        devices.save(device);
    }

    private static BigDecimal decimal(String value) {
        try {
            BigDecimal d = new BigDecimal(value.trim());
            return d.signum() >= 0 && d.compareTo(new BigDecimal("99")) < 0 ? d.setScale(2, java.math.RoundingMode.HALF_UP) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Integer integer(String value) {
        try {
            int i = Integer.parseInt(value.trim());
            return i >= -200 && i <= 0 ? i : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Transactional(readOnly = true)
    public List<DisplayDevice> list() {
        return devices.findAllByOrderByCreatedAtAsc();
    }

    /** Pairs the device with a room and makes sure the room has an active display token. Empty if the device is unknown. */
    @Transactional
    public Optional<DisplayDevice> pair(String friendlyId, UUID roomId, UUID adminId) {
        Optional<DisplayDevice> device = devices.findByFriendlyId(friendlyId == null ? "" : friendlyId.trim().toUpperCase(Locale.ROOT));
        device.ifPresent(d -> {
            tokens.ensureActive(roomId, adminId);
            d.setRoomId(roomId);
            devices.save(d);
        });
        return device;
    }

    @Transactional
    public boolean unpair(String friendlyId) {
        Optional<DisplayDevice> device = devices.findByFriendlyId(friendlyId == null ? "" : friendlyId.trim().toUpperCase(Locale.ROOT));
        device.ifPresent(d -> {
            d.setRoomId(null);
            devices.save(d);
        });
        return device.isPresent();
    }
}
