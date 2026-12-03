package at.mci.igp.raumlotse.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A TRMNL device as administrators see it (feature 026). No credentials. State: UNPAIRED, PAIRED, NOT_AUTHORIZED. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record DisplayDeviceResponse(String friendlyId, String deviceId, String state, UUID roomId, String roomName,
        String house, String floor, Instant lastSeenAt, BigDecimal batteryVoltage, Integer rssi, String firmwareVersion,
        Instant createdAt) {
}
