-- V34__finish_placed_status.sql (CART-05, TAB-304)
-- V31 turned CONFIRMED / PAID orders into PLACED, but the checkout kept writing CONFIRMED / PAID until
-- TAB-304, so databases used in between can have new ones. Same conversion again; the code no longer
-- knows those statuses and couldn't load such rows.
UPDATE orders SET payment_status = 'PAID' WHERE status = 'PAID';
UPDATE orders
SET status = 'PLACED',
    placed_at = COALESCE(placed_at, created_at),
    sent_to_kitchen_at = COALESCE(sent_to_kitchen_at, TIMESTAMPADD(MINUTE, 2, created_at)),
    accept_deadline = COALESCE(accept_deadline, TIMESTAMPADD(MINUTE, 7, created_at))
WHERE status IN ('CONFIRMED', 'PAID');
