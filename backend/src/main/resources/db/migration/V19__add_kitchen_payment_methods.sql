-- kit-06 (TAB-283): accepted payment methods per kitchen
CREATE TABLE IF NOT EXISTS kitchen_payment_methods (
    kitchen_id BIGINT NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    PRIMARY KEY (kitchen_id, payment_method),
    CONSTRAINT fk_kitchen_payment_methods_kitchen FOREIGN KEY (kitchen_id) REFERENCES kitchens(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT IGNORE INTO kitchen_payment_methods (kitchen_id, payment_method)
SELECT id, 'CASH_ON_DELIVERY' FROM kitchens;
