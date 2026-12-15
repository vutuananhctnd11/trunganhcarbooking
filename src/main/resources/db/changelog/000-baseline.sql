--liquibase formatted sql
-- The baseline covers empty databases and leaves existing business tables intact.

--changeset trunganhcar:000-banners dbms:mysql,mariadb
CREATE TABLE IF NOT EXISTS banners (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(200) NOT NULL,
    tagline TEXT,
    badge VARCHAR(100),
    image TEXT NOT NULL,
    alt VARCHAR(255),
    action_text VARCHAR(100),
    action_url VARCHAR(255),
    is_graphic_banner BIT,
    display_order INT,
    status VARCHAR(20) NOT NULL,
    start_at DATETIME(6),
    end_at DATETIME(6),
    created_at DATETIME(6),
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    KEY idx_banner_status (status),
    KEY idx_banner_display_order (display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

--changeset trunganhcar:000-discounts dbms:mysql,mariadb
CREATE TABLE IF NOT EXISTS discounts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(50) NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    discount_type VARCHAR(20) NOT NULL,
    discount_value DECIMAL(12,2) NOT NULL,
    max_discount_amount DECIMAL(12,2),
    min_trip_price DECIMAL(12,2),
    usage_limit INT,
    used_count INT,
    start_at DATETIME(6),
    end_at DATETIME(6),
    is_active BIT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY idx_discount_code (code),
    KEY idx_discount_is_active (is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

--changeset trunganhcar:000-drivers dbms:mysql,mariadb
CREATE TABLE IF NOT EXISTS drivers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(100) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    password VARCHAR(255),
    experience_years INT,
    vehicle_model VARCHAR(100),
    seat_count INT,
    license_plate VARCHAR(20),
    is_active BIT NOT NULL,
    vehicle_color VARCHAR(100),
    rating DOUBLE,
    bio VARCHAR(255),
    avatar_url VARCHAR(500),
    telegram_chat_id VARCHAR(50),
    approval_status VARCHAR(30) NOT NULL,
    approved_at DATETIME(6),
    rejection_reason VARCHAR(255),
    role ENUM ('ROLE_ADMIN', 'ROLE_DRIVER'),
    created_at DATETIME(6),
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY idx_driver_phone (phone),
    UNIQUE KEY idx_driver_license_plate (license_plate),
    KEY idx_driver_approval_status (approval_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

--changeset trunganhcar:000-promotion-trips dbms:mysql,mariadb
CREATE TABLE IF NOT EXISTS promotion_trips (
    id BIGINT NOT NULL AUTO_INCREMENT,
    badge_text VARCHAR(50),
    title VARCHAR(150) NOT NULL,
    slug VARCHAR(150) NOT NULL,
    description VARCHAR(255),
    dropoff_address VARCHAR(255),
    travel_time INT,
    price DECIMAL(12,2) NOT NULL,
    price_unit VARCHAR(100),
    extra_km_price DECIMAL(12,2),
    extra_km_note VARCHAR(100),
    waiting_fee_note VARCHAR(100),
    features TEXT,
    button_text VARCHAR(100),
    display_order INT NOT NULL,
    is_featured BIT NOT NULL,
    is_active BIT NOT NULL,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY idx_promo_trip_slug (slug),
    KEY idx_promo_trip_is_active (is_active),
    KEY idx_promo_trip_display_order (display_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

--changeset trunganhcar:000-trips dbms:mysql,mariadb
CREATE TABLE IF NOT EXISTS trips (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(16) NOT NULL,
    customer_name VARCHAR(100) NOT NULL,
    customer_phone VARCHAR(20) NOT NULL,
    pickup_address VARCHAR(255) NOT NULL,
    pickup_coordinates VARCHAR(255) NOT NULL,
    dropoff_address VARCHAR(255) NOT NULL,
    dropoff_coordinates VARCHAR(255) NOT NULL,
    distance_km DECIMAL(6,2),
    estimated_price DECIMAL(12,2),
    pickup_time DATETIME(6) NOT NULL,
    driver_id BIGINT,
    wait_hours DOUBLE,
    is_round_trip BIT,
    promotion_trip_id BIGINT,
    discount_code VARCHAR(50),
    discount_amount DECIMAL(12,2),
    luggage_option VARCHAR(100),
    note TEXT,
    travel_time BIGINT,
    buffer_minutes INT NOT NULL DEFAULT 30,
    busy_until DATETIME(6),
    status ENUM ('ARRIVING', 'CANCELLED', 'COMPLETED', 'CONFIRMED', 'IN_TRIP', 'PENDING') NOT NULL,
    created_at DATETIME(6),
    updated_at DATETIME(6),
    PRIMARY KEY (id),
    UNIQUE KEY idx_trip_code (code),
    KEY idx_trip_status (status),
    KEY idx_trip_driver_id (driver_id),
    KEY idx_trip_customer_phone (customer_phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
