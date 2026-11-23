CREATE TABLE audit_log (
                           id BIGINT NOT NULL AUTO_INCREMENT,
                           actor_id BIGINT NOT NULL,
                           action VARCHAR(50) NOT NULL,
                           target_user_id BIGINT NOT NULL,
                           created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

                           PRIMARY KEY (id),
                           CONSTRAINT fk_audit_log_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE RESTRICT,
                           CONSTRAINT fk_audit_log_target FOREIGN KEY (target_user_id) REFERENCES users(id) ON DELETE RESTRICT,

                           INDEX idx_audit_log_created_at (created_at DESC, id DESC),
                           INDEX idx_audit_log_target_user (target_user_id)
);