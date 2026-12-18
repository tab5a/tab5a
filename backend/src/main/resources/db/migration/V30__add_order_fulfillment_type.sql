-- TAB-89: record how an order is fulfilled; existing orders remain deliveries.
ALTER TABLE orders
    ADD COLUMN fulfillment_type VARCHAR(24) NOT NULL DEFAULT 'DELIVERY' AFTER cancellation_reason;
ALTER TABLE orders
    ADD CONSTRAINT chk_orders_fulfillment_type
        CHECK (fulfillment_type IN ('DELIVERY', 'PICKUP', 'MEETING_POINT'));
