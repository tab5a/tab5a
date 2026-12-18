-- TAB-87: record an optional reason when an order is cancelled.
ALTER TABLE orders
    ADD COLUMN cancellation_reason VARCHAR(32) NULL AFTER status;
ALTER TABLE orders
    ADD CONSTRAINT chk_orders_cancellation_reason
        CHECK (
            cancellation_reason IS NULL
            OR cancellation_reason IN ('CUSTOMER_REQUEST', 'VENDOR_UNAVAILABLE', 'PAYMENT_ISSUE', 'OTHER')
        );
