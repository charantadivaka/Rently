-- ============================================================
-- Rently DB Schema  v1 — Flyway Migration
-- ============================================================

CREATE TABLE users (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(100)  NOT NULL,
    email           VARCHAR(150)  NOT NULL UNIQUE,
    phone           VARCHAR(20)   NOT NULL UNIQUE,
    password_hash   VARCHAR(255)  NOT NULL,
    role            ENUM('OWNER','RENTER','BOTH','ADMIN') NOT NULL DEFAULT 'RENTER',
    aadhaar_verified BOOLEAN DEFAULT FALSE,
    dl_verified      BOOLEAN DEFAULT FALSE,
    profile_pic_url  VARCHAR(500),
    wallet_balance   DECIMAL(12,2) DEFAULT 0.00,
    avg_rating       DECIMAL(3,2)  DEFAULT 0.00,
    total_reviews    INT DEFAULT 0,
    emergency_contact_name  VARCHAR(100),
    emergency_contact_phone VARCHAR(20),
    is_active        BOOLEAN DEFAULT TRUE,
    created_at       DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE kyc_documents (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    doc_type        ENUM('AADHAAR','DRIVING_LICENSE','VEHICLE_RC') NOT NULL,
    doc_url         VARCHAR(500) NOT NULL,
    status          ENUM('PENDING','VERIFIED','REJECTED') DEFAULT 'PENDING',
    rejection_reason VARCHAR(500),
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE vehicles (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    owner_id            BIGINT NOT NULL,
    vehicle_type        ENUM('BIKE','SCOOTER','CAR','SUV','EV') NOT NULL,
    brand               VARCHAR(80)  NOT NULL,
    model               VARCHAR(80)  NOT NULL,
    year                INT          NOT NULL,
    color               VARCHAR(50),
    registration_no     VARCHAR(30)  NOT NULL UNIQUE,
    base_price_per_hour DECIMAL(10,2) NOT NULL,
    security_deposit    DECIMAL(10,2) NOT NULL DEFAULT 500.00,
    location_address    VARCHAR(300),
    location_lat        DECIMAL(10,8),
    location_lng        DECIMAL(11,8),
    fuel_type           ENUM('PETROL','DIESEL','ELECTRIC','CNG') DEFAULT 'PETROL',
    transmission        ENUM('MANUAL','AUTOMATIC') DEFAULT 'MANUAL',
    seating_capacity    INT DEFAULT 2,
    description         TEXT,
    is_available        BOOLEAN DEFAULT TRUE,
    insurance_valid_until DATE,
    avg_rating          DECIMAL(3,2) DEFAULT 0.00,
    total_trips         INT DEFAULT 0,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE vehicle_media (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    vehicle_id  BIGINT NOT NULL,
    url         VARCHAR(500) NOT NULL,
    media_type  ENUM('IMAGE','VIDEO') DEFAULT 'IMAGE',
    angle_tag   VARCHAR(50) COMMENT 'front,rear,left,right,interior,dashboard',
    is_primary  BOOLEAN DEFAULT FALSE,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE CASCADE
);

CREATE TABLE vehicle_availability (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    vehicle_id      BIGINT NOT NULL,
    available_from  DATETIME NOT NULL,
    available_to    DATETIME NOT NULL,
    is_blocked      BOOLEAN DEFAULT FALSE,
    block_reason    VARCHAR(200),
    FOREIGN KEY (vehicle_id) REFERENCES vehicles(id) ON DELETE CASCADE
);

CREATE TABLE bookings (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_code        VARCHAR(20) NOT NULL UNIQUE,
    vehicle_id          BIGINT NOT NULL,
    renter_id           BIGINT NOT NULL,
    owner_id            BIGINT NOT NULL,
    status              ENUM('PENDING','CONFIRMED','ACTIVE','COMPLETED','CANCELLED','DISPUTED') DEFAULT 'PENDING',
    start_time          DATETIME NOT NULL,
    end_time            DATETIME NOT NULL,
    total_hours         DECIMAL(6,2),
    base_amount         DECIMAL(12,2),
    platform_fee        DECIMAL(12,2),
    security_deposit    DECIMAL(12,2),
    total_amount        DECIMAL(12,2),
    owner_payout        DECIMAL(12,2),
    pickup_location     VARCHAR(300),
    dropoff_location    VARCHAR(300),
    cancellation_reason VARCHAR(500),
    cancelled_at        DATETIME,
    created_at          DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (vehicle_id)  REFERENCES vehicles(id),
    FOREIGN KEY (renter_id)   REFERENCES users(id),
    FOREIGN KEY (owner_id)    REFERENCES users(id)
);

CREATE TABLE inspections (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id      BIGINT NOT NULL,
    inspection_type ENUM('PRE','POST') NOT NULL,
    submitted_by    BIGINT NOT NULL,
    notes           TEXT,
    damage_found    BOOLEAN DEFAULT FALSE,
    owner_signed    BOOLEAN DEFAULT FALSE,
    renter_signed   BOOLEAN DEFAULT FALSE,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (booking_id)    REFERENCES bookings(id),
    FOREIGN KEY (submitted_by)  REFERENCES users(id)
);

CREATE TABLE inspection_media (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    inspection_id   BIGINT NOT NULL,
    url             VARCHAR(500) NOT NULL,
    media_type      ENUM('IMAGE','VIDEO') DEFAULT 'IMAGE',
    angle_tag       VARCHAR(50),
    damage_tag      VARCHAR(100),
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (inspection_id) REFERENCES inspections(id) ON DELETE CASCADE
);

CREATE TABLE payments (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id      BIGINT NOT NULL,
    payment_type    ENUM('BOOKING','SECURITY_DEPOSIT','REFUND','PAYOUT') NOT NULL,
    amount          DECIMAL(12,2) NOT NULL,
    status          ENUM('PENDING','SUCCESS','FAILED','REFUNDED') DEFAULT 'PENDING',
    gateway         VARCHAR(50) DEFAULT 'RAZORPAY',
    gateway_order_id    VARCHAR(200),
    gateway_payment_id  VARCHAR(200),
    gateway_signature   VARCHAR(500),
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    FOREIGN KEY (booking_id) REFERENCES bookings(id)
);

CREATE TABLE chat_rooms (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id  BIGINT NOT NULL UNIQUE,
    owner_id    BIGINT NOT NULL,
    renter_id   BIGINT NOT NULL,
    is_active   BOOLEAN DEFAULT TRUE,
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (booking_id)  REFERENCES bookings(id),
    FOREIGN KEY (owner_id)    REFERENCES users(id),
    FOREIGN KEY (renter_id)   REFERENCES users(id)
);

CREATE TABLE messages (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    room_id     BIGINT NOT NULL,
    sender_id   BIGINT NOT NULL,
    content     TEXT NOT NULL COMMENT 'AES-256 encrypted',
    is_read     BOOLEAN DEFAULT FALSE,
    is_deleted  BOOLEAN DEFAULT FALSE,
    sent_at     DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (room_id)   REFERENCES chat_rooms(id) ON DELETE CASCADE,
    FOREIGN KEY (sender_id) REFERENCES users(id)
);

CREATE TABLE sos_events (
    id                          BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id                  BIGINT NOT NULL,
    triggered_by                BIGINT NOT NULL,
    lat                         DECIMAL(10,8),
    lng                         DECIMAL(11,8),
    address                     VARCHAR(300),
    description                 TEXT,
    status                      ENUM('ACTIVE','RESOLVED') DEFAULT 'ACTIVE',
    emergency_contact_notified  BOOLEAN DEFAULT FALSE,
    resolved_at                 DATETIME,
    created_at                  DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (booking_id)    REFERENCES bookings(id),
    FOREIGN KEY (triggered_by)  REFERENCES users(id)
);

CREATE TABLE gps_pings (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id  BIGINT NOT NULL,
    user_id     BIGINT NOT NULL,
    lat         DECIMAL(10,8) NOT NULL,
    lng         DECIMAL(11,8) NOT NULL,
    speed_kmph  DECIMAL(6,2),
    pinged_at   DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_booking_pinged (booking_id, pinged_at),
    FOREIGN KEY (booking_id) REFERENCES bookings(id),
    FOREIGN KEY (user_id)    REFERENCES users(id)
);

CREATE TABLE reviews (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id      BIGINT NOT NULL,
    reviewer_id     BIGINT NOT NULL,
    reviewee_id     BIGINT NOT NULL,
    vehicle_id      BIGINT,
    rating          INT NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment         TEXT,
    review_type     ENUM('OWNER_TO_RENTER','RENTER_TO_OWNER','RENTER_TO_VEHICLE') NOT NULL,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (booking_id)    REFERENCES bookings(id),
    FOREIGN KEY (reviewer_id)   REFERENCES users(id),
    FOREIGN KEY (reviewee_id)   REFERENCES users(id),
    FOREIGN KEY (vehicle_id)    REFERENCES vehicles(id)
);

CREATE TABLE disputes (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id      BIGINT NOT NULL,
    raised_by       BIGINT NOT NULL,
    against_user    BIGINT NOT NULL,
    type            ENUM('DAMAGE','PAYMENT','BEHAVIOUR','LATE_RETURN','OTHER') NOT NULL,
    description     TEXT NOT NULL,
    status          ENUM('OPEN','UNDER_REVIEW','RESOLVED','CLOSED') DEFAULT 'OPEN',
    resolution      TEXT,
    resolved_by     BIGINT,
    resolved_at     DATETIME,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (booking_id)    REFERENCES bookings(id),
    FOREIGN KEY (raised_by)     REFERENCES users(id),
    FOREIGN KEY (against_user)  REFERENCES users(id)
);

CREATE TABLE notifications (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT NOT NULL,
    title       VARCHAR(200) NOT NULL,
    body        TEXT NOT NULL,
    type        ENUM('BOOKING','PAYMENT','CHAT','SOS','REVIEW','SYSTEM') DEFAULT 'SYSTEM',
    is_read     BOOLEAN DEFAULT FALSE,
    ref_id      BIGINT COMMENT 'booking_id / message_id reference',
    created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE TABLE wallet_transactions (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id         BIGINT NOT NULL,
    amount          DECIMAL(12,2) NOT NULL,
    type            ENUM('CREDIT','DEBIT') NOT NULL,
    description     VARCHAR(300),
    balance_after   DECIMAL(12,2),
    ref_booking_id  BIGINT,
    created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id),
    FOREIGN KEY (ref_booking_id) REFERENCES bookings(id)
);

-- Indexes for performance
CREATE INDEX idx_vehicles_location ON vehicles(location_lat, location_lng);
CREATE INDEX idx_vehicles_type ON vehicles(vehicle_type, is_available);
CREATE INDEX idx_bookings_renter ON bookings(renter_id, status);
CREATE INDEX idx_bookings_owner ON bookings(owner_id, status);
CREATE INDEX idx_bookings_vehicle ON bookings(vehicle_id, start_time, end_time);
CREATE INDEX idx_messages_room ON messages(room_id, sent_at);
CREATE INDEX idx_notifications_user ON notifications(user_id, is_read);
