package at.mci.igp.raumlotse.controller;

import at.mci.igp.raumlotse.domain.DisplayDevice;
import at.mci.igp.raumlotse.dto.Problem;
import at.mci.igp.raumlotse.service.DisplayDeviceService;
import at.mci.igp.raumlotse.service.DisplayTokenService;
import at.mci.igp.raumlotse.service.DoorSignImageService;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Server side of the TRMNL firmware protocol (feature 026): /api/setup, /api/display, /api/log and the image.
 * Devices authenticate with their ID and Access-Token headers; they have neither session nor CSRF token.
 */
@RestController
public class TrmnlController {

    public record SetupResponse(int status, @JsonProperty("api_key") String apiKey, @JsonProperty("friendly_id") String friendlyId,
            @JsonProperty("image_url") String imageUrl, String message) {}

    public record DisplayResponse(int status, @JsonProperty("image_url") String imageUrl, String filename,
            @JsonProperty("refresh_rate") int refreshRate) {}

    private static final Logger log = LoggerFactory.getLogger(TrmnlController.class);
    private static final int MAX_LOG_BYTES = 8192;

    private final DisplayDeviceService devices;
    private final DisplayTokenService tokens;
    private final DoorSignImageService images;
    private final DisplayRequestGuard guard;
    private final String baseUrl;
    private final int refreshSeconds;

    public TrmnlController(DisplayDeviceService devices, DisplayTokenService tokens, DoorSignImageService images,
            DisplayRequestGuard guard, @Value("${app.public-base-url}") String baseUrl,
            @Value("${display.refresh-seconds:900}") int refreshSeconds) {
        this.devices = devices;
        this.tokens = tokens;
        this.images = images;
        this.guard = guard;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.refreshSeconds = refreshSeconds;
    }

    private String imageUrl(String filename) {
        return baseUrl + "/api/display/image/" + filename;
    }

    @GetMapping("/api/setup")
    public ResponseEntity<?> setup(@RequestHeader(value = "ID", required = false) String id, HttpServletRequest request) {
        var limited = guard.limit(request);
        if (limited.isPresent()) {
            return limited.get();
        }
        try {
            var registered = devices.register(id);
            log.info("Display {} registered or re-registered", registered.device().getFriendlyId());
            String file = images.setupImage(registered.device().getFriendlyId()).filename();
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new SetupResponse(200, registered.accessToken(),
                    registered.device().getFriendlyId(), imageUrl(file), "Raumlotse: Bitte dieses Display im Admin-Bereich einem Raum zuordnen."));
        } catch (IllegalArgumentException invalid) {
            return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON)
                    .body(Problem.of(400, "Bad Request", "Geräte-ID fehlt oder ist ungültig."));
        } catch (DisplayDeviceService.LimitReachedException full) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).contentType(MediaType.APPLICATION_JSON)
                    .body(Problem.of(503, "Service Unavailable", full.getMessage()));
        }
    }

    @GetMapping("/api/display")
    public ResponseEntity<?> display(@RequestHeader(value = "ID", required = false) String id,
            @RequestHeader(value = "Access-Token", required = false) String token,
            @RequestHeader(value = "Battery-Voltage", required = false) String battery,
            @RequestHeader(value = "RSSI", required = false) String rssi,
            @RequestHeader(value = "FW-Version", required = false) String firmware, HttpServletRequest request) {
        var limited = guard.limit(request);
        if (limited.isPresent()) {
            return limited.get();
        }
        var device = devices.authenticate(id, token);
        if (device.isEmpty()) {
            return guard.unauthorized(request);
        }
        devices.touch(device.get(), battery, rssi, firmware);
        String file = fileFor(device.get());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(new DisplayResponse(0, imageUrl(file), file, refreshSeconds));
    }

    private String fileFor(DisplayDevice device) {
        if (device.getRoomId() == null) {
            return images.setupImage(device.getFriendlyId()).filename();
        }
        if (!tokens.hasActiveToken(device.getRoomId())) {
            return images.deniedImage().filename();
        }
        return images.roomImage(device.getRoomId()).filename();
    }

    /** The file name is the credential (the firmware sends no header when downloading). */
    @GetMapping("/api/display/image/{filename}")
    public ResponseEntity<?> image(@PathVariable String filename, HttpServletRequest request) {
        var limited = guard.limit(request);
        if (limited.isPresent()) {
            return limited.get();
        }
        return images.find(filename)
                .<ResponseEntity<?>>map(png -> ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
                        .cacheControl(CacheControl.noStore()).body(png))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).build());
    }

    @PostMapping("/api/log")
    public ResponseEntity<?> log(@RequestHeader(value = "ID", required = false) String id,
            @RequestHeader(value = "Access-Token", required = false) String token, HttpServletRequest request) throws IOException {
        var limited = guard.limit(request);
        if (limited.isPresent()) {
            return limited.get();
        }
        var device = devices.authenticate(id, token);
        if (device.isEmpty()) {
            return guard.unauthorized(request);
        }
        byte[] body = request.getInputStream().readNBytes(MAX_LOG_BYTES);
        devices.recordLog(device.get(), new String(body, StandardCharsets.UTF_8));
        return ResponseEntity.noContent().build();
    }
}
