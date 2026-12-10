-- V13__create_menu_item_options_tables.sql
-- KIT-02 (TAB-181): option groups (e.g. Size, Extras) and their options for menu items.
-- One statement per table so the H2 test database (MySQL mode) accepts it too.

CREATE TABLE IF NOT EXISTS menu_item_option_groups (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    menu_item_id BIGINT NOT NULL,
    name VARCHAR(60) NOT NULL,
    is_required BOOLEAN NOT NULL DEFAULT FALSE,
    min_select INT NOT NULL DEFAULT 0,
    max_select INT NOT NULL DEFAULT 1,
    sort_order INT NOT NULL DEFAULT 0,
    INDEX idx_option_groups_menu_item_id (menu_item_id),
    CONSTRAINT fk_option_groups_menu_item FOREIGN KEY (menu_item_id) REFERENCES menu_items(id) ON DELETE CASCADE,
    CONSTRAINT chk_option_groups_select_range CHECK (min_select >= 0 AND max_select >= 1 AND min_select <= max_select),
    CONSTRAINT chk_option_groups_required CHECK (is_required = FALSE OR min_select >= 1)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS menu_item_options (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_id BIGINT NOT NULL,
    name VARCHAR(60) NOT NULL,
    extra_price DECIMAL(10,2) NOT NULL DEFAULT 0,
    sort_order INT NOT NULL DEFAULT 0,
    INDEX idx_options_group_id (group_id),
    CONSTRAINT fk_options_group FOREIGN KEY (group_id) REFERENCES menu_item_option_groups(id) ON DELETE CASCADE,
    CONSTRAINT chk_options_extra_price CHECK (extra_price >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
