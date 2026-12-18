-- V36__create_device_tokens.sql
-- ORD-06 (TAB-326): each device's FCM token, so order pushes reach every phone a user is signed in on.
-- A token belongs to one user at a time: signing in as someone else on the same phone moves it.

CREATE TABLE IF NOT EXISTS device_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token VARCHAR(512) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_device_tokens_token UNIQUE (token),
    CONSTRAINT fk_device_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

CREATE INDEX idx_device_tokens_user ON device_tokens (user_id);
