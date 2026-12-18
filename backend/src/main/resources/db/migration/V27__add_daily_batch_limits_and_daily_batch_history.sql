-- TAB-363: daily kitchen preparation limits and per-Cairo-day batch history.
-- One change per ALTER so the H2 test database can run it too (same result on MySQL).
ALTER TABLE menu_items ADD COLUMN daily_batch_limit INT NULL AFTER max_quantity_per_order;
ALTER TABLE menu_items ADD CONSTRAINT chk_menu_items_daily_batch_limit_positive
    CHECK (daily_batch_limit IS NULL OR daily_batch_limit > 0);

CREATE TABLE menu_item_daily_batches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    menu_item_id BIGINT NOT NULL,
    business_date DATE NOT NULL,
    daily_limit INT NULL,
    reserved_portions INT NOT NULL DEFAULT 0,
    batch_start_time TIMESTAMP(6) NULL,
    sellout_time TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    CONSTRAINT uq_menu_item_daily_batches_item_date UNIQUE (menu_item_id, business_date),
    CONSTRAINT fk_menu_item_daily_batches_menu_item
        FOREIGN KEY (menu_item_id) REFERENCES menu_items(id) ON DELETE RESTRICT,
    CONSTRAINT chk_menu_item_daily_batches_limit_positive
        CHECK (daily_limit IS NULL OR daily_limit > 0),
    CONSTRAINT chk_menu_item_daily_batches_reserved_nonnegative
        CHECK (reserved_portions >= 0),
    INDEX idx_menu_item_daily_batches_date (business_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
