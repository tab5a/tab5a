CREATE TABLE vendor_support_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    vendor_id BIGINT NOT NULL,
    category VARCHAR(32) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    admin_response TEXT NULL,
    internal_note TEXT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_vendor_support_vendor FOREIGN KEY (vendor_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_vendor_support_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'RESOLVED')),
    CONSTRAINT chk_vendor_support_category CHECK (category IN ('ORDER_ISSUE', 'ACCOUNT_ISSUE', 'PLATFORM_ISSUE', 'OTHER')),
    INDEX idx_vendor_support_owner (vendor_id, created_at DESC),
    INDEX idx_vendor_support_queue (status, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
