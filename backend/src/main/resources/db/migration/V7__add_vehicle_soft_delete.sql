-- Add soft-delete flag for vehicles so historical bookings and reviews retain valid FK references
ALTER TABLE vehicles
    ADD COLUMN is_deleted BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_vehicles_active_search
    ON vehicles (is_deleted, is_available, vehicle_type, base_price_per_hour);
