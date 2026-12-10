-- KIT-04 (TAB-183): a dish can be on offer for a while. Times are UTC.
-- The offer is active when offer_price < price and offer_ends_at is null or in the future;
-- the menu endpoint decides that, so an expired offer needs no clean-up job.
ALTER TABLE menu_items ADD COLUMN offer_price DECIMAL(10,2) NULL AFTER price;
ALTER TABLE menu_items ADD COLUMN offer_ends_at TIMESTAMP(6) NULL AFTER offer_price;
ALTER TABLE menu_items ADD CONSTRAINT chk_menu_items_offer_price_positive CHECK (offer_price IS NULL OR offer_price > 0);
