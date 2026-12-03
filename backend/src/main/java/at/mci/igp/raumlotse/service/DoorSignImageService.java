package at.mci.igp.raumlotse.service;

import at.mci.igp.raumlotse.dto.DoorSignResponse;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

/**
 * Door-sign images for the TRMNL (feature 026), cached in memory: one image per room (the latest) plus the setup
 * and "not authorized" screens. The firmware downloads the image without any header, so the file name is an
 * unguessable capability (24 characters of an HMAC with a per-process secret over room and content). It stays the
 * same while the content is unchanged and changes when the content changes; a restart changes it once.
 */
@Service
public class DoorSignImageService {

    public record Image(String filename) {}

    private final DoorSignService signs;
    private final DoorSignRenderer renderer;
    private final ObjectMapper json;
    private final Clock clock;
    private final byte[] secret = new byte[32];
    private final Map<String, byte[]> imagesByName = new ConcurrentHashMap<>();
    private final Map<String, String> currentNameByScope = new ConcurrentHashMap<>();

    public DoorSignImageService(DoorSignService signs, DoorSignRenderer renderer, ObjectMapper json, Clock clock) {
        this.signs = signs;
        this.renderer = renderer;
        this.json = json;
        this.clock = clock;
        new SecureRandom().nextBytes(secret);
    }

    /** Image of the room's current door sign; rendered only when the sign data changed. */
    public Image roomImage(UUID roomId) {
        var now = clock.instant();
        DoorSignResponse sign = signs.build(roomId, now);
        String name = name("room:" + roomId + ":" + json.writeValueAsString(sign));
        return store("room:" + roomId, name, () -> renderer.render(sign, now));
    }

    public Image setupImage(String friendlyId) {
        return store("setup:" + friendlyId, name("setup:" + friendlyId), () -> renderer.renderSetup(friendlyId));
    }

    public Image deniedImage() {
        return store("denied", name("denied"), renderer::renderUnauthorized);
    }

    /** The PNG for a file name handed out before; empty for anything else. */
    public Optional<byte[]> find(String filename) {
        if (filename == null || !filename.matches("[A-Za-z0-9_-]{24}\\.png")) {
            return Optional.empty();
        }
        return Optional.ofNullable(imagesByName.get(filename));
    }

    private Image store(String scope, String name, java.util.function.Supplier<byte[]> render) {
        imagesByName.computeIfAbsent(name, n -> render.get());
        String old = currentNameByScope.put(scope, name);
        if (old != null && !old.equals(name)) {
            imagesByName.remove(old);
        }
        return new Image(name);
    }

    private String name(String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] digest = mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest).substring(0, 24) + ".png";
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException(e);
        }
    }
}
