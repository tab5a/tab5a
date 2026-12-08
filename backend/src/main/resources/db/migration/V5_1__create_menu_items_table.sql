-- V5__create_menu_items_table.sql
-- Menu items table for vendor menu management

CREATE TABLE IF NOT EXISTS menu_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    vendor_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(300) NOT NULL DEFAULT '',
    price DECIMAL(10, 2) NOT NULL,
    prep_time_minutes INT NOT NULL DEFAULT 30,
    category VARCHAR(60) NOT NULL DEFAULT 'Single Portions',
    image_key VARCHAR(512) NULL,
    max_quantity_per_order INT NULL,
    is_sold_out BOOLEAN NOT NULL DEFAULT FALSE,
    is_available BOOLEAN NOT NULL DEFAULT TRUE,
    deleted_at TIMESTAMP NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_menu_items_vendor_id (vendor_id),
    INDEX idx_menu_items_vendor_deleted (vendor_id, deleted_at),
    CONSTRAINT fk_menu_items_vendor FOREIGN KEY (vendor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
