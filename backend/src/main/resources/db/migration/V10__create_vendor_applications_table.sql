-- V10__create_vendor_applications_table.sql
-- Vendor onboarding applications table (TAB-52 / VEND-01, VEND-03, VEND-04, ADM-04, ADM-05)

CREATE TABLE IF NOT EXISTS vendor_applications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    kitchen_name VARCHAR(120) NOT NULL,
    phone_number VARCHAR(20) NOT NULL,
    neighborhood_area VARCHAR(100) NOT NULL,
    exact_address VARCHAR(255) NOT NULL,
    primary_category VARCHAR(40) NOT NULL,
    kitchen_bio VARCHAR(180) NULL,
    accepted_terms BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reviewed_by_admin_id BIGINT NULL,
    reviewed_at TIMESTAMP(6) NULL,
    rejection_reason VARCHAR(500) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    CONSTRAINT fk_vendor_applications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_vendor_applications_reviewer FOREIGN KEY (reviewed_by_admin_id) REFERENCES users(id) ON DELETE RESTRICT,

    INDEX idx_vendor_applications_user_status (user_id, status),
    INDEX idx_vendor_applications_user_latest (user_id, created_at DESC, id DESC),
    INDEX idx_vendor_applications_status_created (status, created_at DESC),
    INDEX idx_vendor_applications_category (primary_category),
    INDEX idx_vendor_applications_neighborhood (neighborhood_area)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
