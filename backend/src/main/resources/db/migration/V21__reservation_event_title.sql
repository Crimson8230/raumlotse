-- Feature 022: public event title of a reservation. Nullable on purpose: reservations that exist before this
-- feature keep no title (no default, no backfill); the application requires one on create and on edit.
ALTER TABLE reservation ADD COLUMN event_title VARCHAR(100);
