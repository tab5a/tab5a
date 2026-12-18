-- One change per statement so the H2 test database (MySQL mode) accepts it too.
-- Split on 2026-12-18 (same effect on MySQL); FlywayChecksumRealignment updates the stored checksum.
ALTER TABLE audit_log MODIFY COLUMN target_user_id BIGINT NULL;
ALTER TABLE audit_log ADD COLUMN target_menu_item_id BIGINT NULL AFTER target_user_id;
ALTER TABLE audit_log ADD COLUMN reason VARCHAR(500) NULL AFTER target_menu_item_id;
CREATE INDEX idx_audit_log_target_menu_item ON audit_log (target_menu_item_id);
ALTER TABLE audit_log ADD CONSTRAINT fk_audit_log_target_menu_item
    FOREIGN KEY (target_menu_item_id) REFERENCES menu_items(id) ON DELETE RESTRICT;

CREATE TABLE vendor_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT NOT NULL,
    notification_type VARCHAR(50) NOT NULL,
    title VARCHAR(120) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    read_at TIMESTAMP(6) NULL,

    PRIMARY KEY (id),
    CONSTRAINT fk_vendor_notifications_recipient
        FOREIGN KEY (recipient_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_vendor_notifications_recipient_created
        (recipient_user_id, created_at DESC, id DESC)
);
