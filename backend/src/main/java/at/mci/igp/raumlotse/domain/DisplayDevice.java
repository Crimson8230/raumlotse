package at.mci.igp.raumlotse.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** A TRMNL e-ink display that registered itself (feature 026); shows one room once an administrator paired it. */
@Entity
@Table(name = "display_device")
public class DisplayDevice {

    @Id
    private UUID id;

    @Column(name = "device_id", nullable = false, length = 32)
    private String deviceId;

    @Column(name = "friendly_id", nullable = false, length = 6)
    private String friendlyId;

    @Column(name = "access_token_hash", nullable = false, length = 64)
    private String accessTokenHash;

    @Column(name = "room_id")
    private UUID roomId;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(name = "battery_voltage")
    private BigDecimal batteryVoltage;

    private Integer rssi;

    @Column(name = "firmware_version", length = 32)
    private String firmwareVersion;

    @Column(name = "last_log", length = 500)
    private String lastLog;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected DisplayDevice() {
    }

    public DisplayDevice(String deviceId, String friendlyId, String accessTokenHash, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.deviceId = deviceId;
        this.friendlyId = friendlyId;
        this.accessTokenHash = accessTokenHash;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public String getDeviceId() { return deviceId; }
    public String getFriendlyId() { return friendlyId; }
    public String getAccessTokenHash() { return accessTokenHash; }
    public void setAccessTokenHash(String hash) { this.accessTokenHash = hash; }
    public UUID getRoomId() { return roomId; }
    public void setRoomId(UUID roomId) { this.roomId = roomId; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public BigDecimal getBatteryVoltage() { return batteryVoltage; }
    public Integer getRssi() { return rssi; }
    public String getFirmwareVersion() { return firmwareVersion; }
    public String getLastLog() { return lastLog; }
    public Instant getCreatedAt() { return createdAt; }

    public void seen(Instant at, BigDecimal batteryVoltage, Integer rssi, String firmwareVersion) {
        this.lastSeenAt = at;
        if (batteryVoltage != null) this.batteryVoltage = batteryVoltage;
        if (rssi != null) this.rssi = rssi;
        if (firmwareVersion != null) this.firmwareVersion = firmwareVersion.length() > 32 ? firmwareVersion.substring(0, 32) : firmwareVersion;
    }

    public void setLastLog(String log) {
        this.lastLog = log == null ? null : (log.length() > 500 ? log.substring(0, 500) : log);
    }

    @Override
    public String toString() {
        return "DisplayDevice[friendlyId=" + friendlyId + ", roomId=" + roomId + "]";
    }
}
