-- Feature 027: floor displays (Etagen-Display). Purely additive: only new tables, no change to existing tables or data.
-- A display belongs to a floor, carries its own access token (hash only), can be placed on the floor's map and
-- attached to the path network like a room (features 012/023).
CREATE TABLE floor_display (
    id         UUID PRIMARY KEY,
    floor_id   UUID         NOT NULL REFERENCES floor (id) ON DELETE CASCADE,
    name       VARCHAR(80)  NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_floor_display_name CHECK (length(btrim(name)) > 0)
);

CREATE INDEX ix_floor_display_floor ON floor_display (floor_id);
CREATE UNIQUE INDEX uq_floor_display_name ON floor_display (floor_id, lower(name));

CREATE TABLE floor_display_token (
    id               UUID PRIMARY KEY,
    floor_display_id UUID        NOT NULL REFERENCES floor_display (id) ON DELETE CASCADE,
    token_hash       CHAR(64)    NOT NULL UNIQUE,
    created_at       TIMESTAMPTZ NOT NULL,
    created_by       UUID,
    revoked_at       TIMESTAMPTZ,
    last_used_at     TIMESTAMPTZ
);

-- At most one active (not revoked) token per display.
CREATE UNIQUE INDEX uq_floor_display_token_active ON floor_display_token (floor_display_id) WHERE revoked_at IS NULL;

CREATE TABLE floor_display_placement (
    floor_display_id UUID PRIMARY KEY REFERENCES floor_display (id) ON DELETE CASCADE,
    map_id           UUID           NOT NULL REFERENCES floor_map (id) ON DELETE CASCADE,
    x                NUMERIC(6, 5)  NOT NULL,
    y                NUMERIC(6, 5)  NOT NULL,
    CONSTRAINT ck_floor_display_placement_x CHECK (x >= 0 AND x <= 1),
    CONSTRAINT ck_floor_display_placement_y CHECK (y >= 0 AND y <= 1),
    CONSTRAINT uq_floor_display_placement_map UNIQUE (floor_display_id, map_id)
);

CREATE INDEX ix_floor_display_placement_map ON floor_display_placement (map_id);

CREATE TABLE floor_display_path_attachment (
    floor_display_id UUID PRIMARY KEY,
    map_id           UUID NOT NULL,
    waypoint_id      UUID NOT NULL,
    CONSTRAINT fk_floor_display_attachment_placement FOREIGN KEY (floor_display_id, map_id)
        REFERENCES floor_display_placement (floor_display_id, map_id) ON DELETE CASCADE,
    CONSTRAINT fk_floor_display_attachment_waypoint FOREIGN KEY (waypoint_id, map_id)
        REFERENCES path_waypoint (id, map_id) ON DELETE CASCADE
);

CREATE INDEX ix_floor_display_attachment_map ON floor_display_path_attachment (map_id);
