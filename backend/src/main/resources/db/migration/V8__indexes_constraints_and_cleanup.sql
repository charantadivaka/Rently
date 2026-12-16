-- Add missing performance indexes, prevent duplicate reviews at DB level,
-- add FK on disputes.resolved_by, and align disputes status/resolution schema drift.

CREATE INDEX idx_payments_gateway_order
    ON payments (gateway_order_id);

CREATE INDEX idx_payments_booking_type_status
    ON payments (booking_id, payment_type, status);

CREATE INDEX idx_disputes_status
    ON disputes (status);

CREATE INDEX idx_kyc_status_created
    ON kyc_documents (status, created_at);

CREATE INDEX idx_sos_events_status
    ON sos_events (status);

CREATE INDEX idx_vehicle_avail_window
    ON vehicle_availability (vehicle_id, is_blocked, available_from, available_to);

CREATE INDEX idx_reviews_vehicle_created
    ON reviews (vehicle_id, created_at);

ALTER TABLE reviews
    ADD CONSTRAINT uk_booking_reviewer_type
        UNIQUE (booking_id, reviewer_id, review_type);

-- Reconcile legacy disputes rows and column drift before enforcing default status & FK
UPDATE disputes
SET status = 'PENDING'
WHERE status = 'OPEN';

UPDATE disputes
SET admin_resolution = resolution
WHERE admin_resolution IS NULL AND resolution IS NOT NULL;

ALTER TABLE disputes
    MODIFY COLUMN status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    DROP COLUMN resolution,
    ADD CONSTRAINT fk_disputes_resolved_by
        FOREIGN KEY (resolved_by) REFERENCES users(id);
