-- CART-06 (TAB-288): a cart line can carry the options the customer picked (e.g. Large + Extra rice).
-- The same dish with different options is a separate line, so the line key becomes
-- (cart, dish, chosen options). options_key holds the sorted option ids, e.g. "3,7" ('' = none).
ALTER TABLE cart_items ADD COLUMN options_key VARCHAR(255) NOT NULL DEFAULT '' AFTER menu_item_id;
-- add the new key before dropping the old one: MySQL needs an index starting with cart_id for fk_cart_items_cart
ALTER TABLE cart_items ADD CONSTRAINT uq_cart_items_cart_menu_item_options UNIQUE (cart_id, menu_item_id, options_key);
ALTER TABLE cart_items DROP CONSTRAINT uq_cart_items_cart_menu_item;

CREATE TABLE IF NOT EXISTS cart_item_options (
    cart_item_id BIGINT NOT NULL,
    option_id BIGINT NOT NULL,
    PRIMARY KEY (cart_item_id, option_id),
    INDEX idx_cart_item_options_option_id (option_id),
    CONSTRAINT fk_cart_item_options_cart_item FOREIGN KEY (cart_item_id) REFERENCES cart_items(id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_item_options_option FOREIGN KEY (option_id) REFERENCES menu_item_options(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
