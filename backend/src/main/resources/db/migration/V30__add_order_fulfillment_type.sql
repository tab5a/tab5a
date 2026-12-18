-- TAB-89: record how an order is fulfilled; existing orders remain deliveries.
-- One change per ALTER so the H2 test database can run it too (same result on MySQL).
ALTER TABLE orders ADD COLUMN fulfillment_type VARCHAR(24) NOT NULL DEFAULT 'DELIVERY' AFTER cancellation_reason;
ALTER TABLE orders ADD CONSTRAINT chk_orders_fulfillment_type
        CHECK (fulfillment_type IN ('DELIVERY', 'PICKUP', 'MEETING_POINT'));
