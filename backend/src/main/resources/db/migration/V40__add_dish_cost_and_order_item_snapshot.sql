ALTER TABLE menu_items
    ADD COLUMN cost_price DECIMAL(10, 2) NULL;

ALTER TABLE menu_items
    ADD CONSTRAINT chk_menu_items_cost_price CHECK (cost_price IS NULL OR cost_price >= 0);

ALTER TABLE order_items
    ADD COLUMN unit_cost DECIMAL(10, 2) NULL;

ALTER TABLE order_items
    ADD COLUMN is_offer BOOLEAN NOT NULL DEFAULT FALSE;
