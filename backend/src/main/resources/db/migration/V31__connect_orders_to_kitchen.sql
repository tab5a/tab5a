-- V31__connect_orders_to_kitchen.sql
-- CART-05 (TAB-189 / TAB-303): connects checkout orders to the kitchen.
--   * payment is tracked in payment_status; the order status only says where the order is
--   * timestamps for the 2-minute grace period, the 5-minute accept deadline and later steps
--   * order_items.options_text keeps the chosen options as text
--   * order_status_history records every status move
-- One column per statement so the H2 test database (MySQL mode) accepts it too.

ALTER TABLE orders ADD COLUMN payment_status VARCHAR(20) NOT NULL DEFAULT 'PENDING';
ALTER TABLE orders ADD COLUMN placed_at TIMESTAMP(6) NULL;
ALTER TABLE orders ADD COLUMN sent_to_kitchen_at TIMESTAMP(6) NULL;
ALTER TABLE orders ADD COLUMN accept_deadline TIMESTAMP(6) NULL;
ALTER TABLE orders ADD COLUMN vendor_notified_at TIMESTAMP(6) NULL;
ALTER TABLE orders ADD COLUMN accepted_at TIMESTAMP(6) NULL;
ALTER TABLE orders ADD COLUMN promised_at TIMESTAMP(6) NULL;
ALTER TABLE orders ADD COLUMN delivered_at TIMESTAMP(6) NULL;
ALTER TABLE orders ADD COLUMN commission_amount DECIMAL(10,2) NULL;
ALTER TABLE orders ADD COLUMN reason_code VARCHAR(40) NULL;
ALTER TABLE orders ADD COLUMN reason_note VARCHAR(500) NULL;
ALTER TABLE orders ADD COLUMN cancelled_by VARCHAR(20) NULL;
ALTER TABLE orders ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

-- The vendor's live queue: this kitchen's orders in a status, by when they reached the kitchen.
CREATE INDEX idx_orders_vendor_status_sent ON orders (vendor_id, status, sent_to_kitchen_at);

ALTER TABLE order_items ADD COLUMN options_text VARCHAR(500) NULL;

CREATE TABLE IF NOT EXISTS order_status_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    from_status VARCHAR(20) NULL,
    to_status VARCHAR(20) NOT NULL,
    changed_by_type VARCHAR(20) NOT NULL,
    changed_by_user_id BIGINT NULL,
    reason_code VARCHAR(40) NULL,
    reason_note VARCHAR(500) NULL,
    changed_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    CONSTRAINT fk_order_status_history_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    INDEX idx_order_status_history_order (order_id, changed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Existing orders: CONFIRMED (cash) and PAID (online) both become PLACED; payment moves to payment_status.
UPDATE orders SET payment_status = 'PAID' WHERE status IN ('PAID', 'DELIVERED');
UPDATE orders SET status = 'PLACED' WHERE status IN ('CONFIRMED', 'PAID');
-- Old placed orders get the same timers a new one would, so the timer job (ORD-03) expires them
-- instead of leaving them PLACED forever.
UPDATE orders
SET placed_at = created_at,
    sent_to_kitchen_at = TIMESTAMPADD(MINUTE, 2, created_at),
    accept_deadline = TIMESTAMPADD(MINUTE, 7, created_at)
WHERE status = 'PLACED';
