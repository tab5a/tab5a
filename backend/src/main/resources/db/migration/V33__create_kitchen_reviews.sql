CREATE TABLE kitchen_reviews (
    id BIGINT NOT NULL AUTO_INCREMENT,
    kitchen_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    rating TINYINT NOT NULL,
    review_text VARCHAR(1000) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uq_kitchen_reviews_order UNIQUE (order_id),
    CONSTRAINT fk_kitchen_reviews_kitchen FOREIGN KEY (kitchen_id) REFERENCES kitchens(id) ON DELETE RESTRICT,
    CONSTRAINT fk_kitchen_reviews_customer FOREIGN KEY (customer_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_kitchen_reviews_order FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE RESTRICT,
    CONSTRAINT chk_kitchen_reviews_rating CHECK (rating BETWEEN 1 AND 5),
    INDEX idx_kitchen_reviews_kitchen_date (kitchen_id, created_at DESC),
    INDEX idx_kitchen_reviews_customer (customer_id, created_at DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

UPDATE kitchens SET rating=0.00, rating_count=0;
