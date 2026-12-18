-- TAB-87: record an optional reason when an order is cancelled.
-- One change per ALTER so the H2 test database can run it too (same result on MySQL).
ALTER TABLE orders ADD COLUMN cancellation_reason VARCHAR(32) NULL AFTER status;
ALTER TABLE orders ADD CONSTRAINT chk_orders_cancellation_reason
        CHECK (
            cancellation_reason IS NULL
            OR cancellation_reason IN ('CUSTOMER_REQUEST', 'VENDOR_UNAVAILABLE', 'PAYMENT_ISSUE', 'OTHER')
        );
