-- Reconcile JPA entities with database schema for Hibernate ddl-auto: validate

-- 1. Add missing audit timestamp columns to vehicle_availability
ALTER TABLE vehicle_availability
    ADD COLUMN created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP;

-- 2. Convert remaining ENUM columns to VARCHAR for Hibernate EnumType.STRING / String validation
ALTER TABLE users MODIFY COLUMN role VARCHAR(50) NOT NULL DEFAULT 'RENTER';
ALTER TABLE vehicles MODIFY COLUMN vehicle_type VARCHAR(50) NOT NULL;
ALTER TABLE vehicles MODIFY COLUMN fuel_type VARCHAR(20) DEFAULT 'PETROL';
ALTER TABLE vehicles MODIFY COLUMN transmission VARCHAR(20) DEFAULT 'MANUAL';
ALTER TABLE bookings MODIFY COLUMN status VARCHAR(50) NOT NULL DEFAULT 'PENDING';
ALTER TABLE inspections MODIFY COLUMN inspection_type VARCHAR(10) NOT NULL;
ALTER TABLE disputes MODIFY COLUMN type VARCHAR(50) NOT NULL DEFAULT 'OTHER';
ALTER TABLE notifications MODIFY COLUMN type VARCHAR(50) DEFAULT 'SYSTEM';
ALTER TABLE wallet_transactions MODIFY COLUMN type VARCHAR(20) NOT NULL;
