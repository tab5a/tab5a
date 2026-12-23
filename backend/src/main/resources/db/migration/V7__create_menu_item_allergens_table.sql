-- V7__create_menu_item_allergens_table.sql
-- allergen tags join table for menu_items

CREATE TABLE IF NOT EXISTS menu_item_allergens (
    menu_item_id BIGINT NOT NULL,
    allergen VARCHAR(30) NOT NULL,
    PRIMARY KEY (menu_item_id, allergen),
    CONSTRAINT fk_menu_item_allergens_item FOREIGN KEY (menu_item_id) REFERENCES menu_items(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
