-- V45: Add post reposts, quote posts, and missing interaction/search indexes.
-- Note: One ALTER TABLE ... ADD COLUMN statement per column for H2 MySQL-mode compatibility.

ALTER TABLE posts ADD COLUMN reposts_count INT NOT NULL DEFAULT 0;
ALTER TABLE posts ADD COLUMN quotes_count INT NOT NULL DEFAULT 0;
ALTER TABLE posts ADD COLUMN quoted_post_id BIGINT NULL;
ALTER TABLE posts ADD COLUMN has_quoted_post BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE posts ADD CONSTRAINT fk_posts_quoted_post FOREIGN KEY (quoted_post_id) REFERENCES posts (id) ON DELETE SET NULL;
CREATE INDEX idx_posts_quoted_post ON posts (quoted_post_id);

CREATE TABLE post_reposts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    post_id BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_post_reposts_user_post UNIQUE (user_id, post_id),
    CONSTRAINT fk_post_reposts_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT fk_post_reposts_post FOREIGN KEY (post_id) REFERENCES posts (id) ON DELETE CASCADE
);

CREATE INDEX idx_post_reposts_post_id ON post_reposts (post_id);
CREATE INDEX idx_post_reposts_user_created ON post_reposts (user_id, created_at);
CREATE INDEX idx_post_reposts_created ON post_reposts (created_at);

CREATE INDEX idx_post_likes_post_id ON post_likes (post_id);
CREATE INDEX idx_post_bookmarks_user_created ON post_bookmarks (user_id, created_at);
CREATE INDEX idx_users_name ON users (name);
CREATE INDEX idx_kitchens_active_name ON kitchens (is_active, name);
