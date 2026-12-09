-- V10__create_kitchens_table.sql
-- Kitchen discovery table for DISC-01 (TAB-174)
-- Contains only public vendor onboarding fields + future community attributes

CREATE TABLE IF NOT EXISTS kitchens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    owner_user_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    neighborhood_area VARCHAR(100) NOT NULL,
    primary_category VARCHAR(40) NOT NULL,
    bio VARCHAR(180) NULL,
    rating DECIMAL(3,2) NOT NULL DEFAULT 0.00,
    rating_count INT NOT NULL DEFAULT 0,
    follower_count INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    CONSTRAINT uq_kitchens_owner_user UNIQUE (owner_user_id),
    CONSTRAINT fk_kitchens_owner_user FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE RESTRICT,

    INDEX idx_kitchens_active_popular (is_active, follower_count DESC, rating DESC),
    INDEX idx_kitchens_active_area (is_active, neighborhood_area)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
