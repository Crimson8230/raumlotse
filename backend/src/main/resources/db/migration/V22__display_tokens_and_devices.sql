-- Feature 026: display tokens (per room, hash only), TRMNL devices and the short check-in code of a room.
CREATE TABLE display_token (
    id           UUID PRIMARY KEY,
    room_id      UUID        NOT NULL REFERENCES room (id) ON DELETE CASCADE,
    token_hash   CHAR(64)    NOT NULL UNIQUE,
    created_at   TIMESTAMPTZ NOT NULL,
    created_by   UUID,
    revoked_at   TIMESTAMPTZ,
    last_used_at TIMESTAMPTZ
);

-- At most one active (not revoked) token per room.
CREATE UNIQUE INDEX uq_display_token_active_room ON display_token (room_id) WHERE revoked_at IS NULL;

CREATE TABLE display_device (
    id                UUID PRIMARY KEY,
    device_id         VARCHAR(32) NOT NULL UNIQUE,
    friendly_id       VARCHAR(6)  NOT NULL UNIQUE,
    access_token_hash CHAR(64)    NOT NULL,
    room_id           UUID REFERENCES room (id) ON DELETE SET NULL,
    last_seen_at      TIMESTAMPTZ,
    battery_voltage   NUMERIC(4, 2),
    rssi              INTEGER,
    firmware_version  VARCHAR(32),
    last_log          VARCHAR(500),
    created_at        TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_display_device_room ON display_device (room_id);

ALTER TABLE room ADD COLUMN check_in_code VARCHAR(8);
CREATE UNIQUE INDEX uq_room_check_in_code ON room (check_in_code) WHERE check_in_code IS NOT NULL;
