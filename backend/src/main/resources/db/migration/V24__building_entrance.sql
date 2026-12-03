-- Feature 028: building entrance (Gebäudeeingang). Purely additive: only a new table, no change to existing tables or data.
-- One entrance per building, placed on the map of the ground floor and optionally attached to a waypoint of the
-- path network (features 012/023). Directions from the entrance to a room are computed on request, not stored.
CREATE TABLE building_entrance (
    id          UUID PRIMARY KEY,
    building_id UUID          NOT NULL UNIQUE REFERENCES building (id) ON DELETE CASCADE,
    map_id      UUID          NOT NULL REFERENCES floor_map (id) ON DELETE CASCADE,
    x           NUMERIC(6, 5) NOT NULL,
    y           NUMERIC(6, 5) NOT NULL,
    waypoint_id UUID,
    created_at  TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_building_entrance_x CHECK (x >= 0 AND x <= 1),
    CONSTRAINT ck_building_entrance_y CHECK (y >= 0 AND y <= 1),
    CONSTRAINT uq_building_entrance_map UNIQUE (id, map_id),
    -- Deleting the waypoint only releases the attachment; the entrance itself stays.
    CONSTRAINT fk_building_entrance_waypoint FOREIGN KEY (waypoint_id, map_id)
        REFERENCES path_waypoint (id, map_id) ON DELETE SET NULL (waypoint_id)
);

CREATE INDEX ix_building_entrance_map ON building_entrance (map_id);
