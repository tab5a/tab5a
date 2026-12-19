-- V46: Add mention token labels, explicit edited_at timestamps on posts & comments,
-- and 1-level-deep threaded comment replies with cascade delete.
-- Note: One ALTER TABLE ... ADD COLUMN statement per column for H2 MySQL-mode compatibility.

ALTER TABLE posts ADD COLUMN edited_at TIMESTAMP NULL;

ALTER TABLE post_mentions ADD COLUMN label VARCHAR(120) NULL;

ALTER TABLE post_comments ADD COLUMN parent_comment_id BIGINT NULL;
ALTER TABLE post_comments ADD COLUMN reply_to_user_id BIGINT NULL;
ALTER TABLE post_comments ADD COLUMN edited_at TIMESTAMP NULL;
ALTER TABLE post_comments ADD CONSTRAINT fk_post_comments_parent
    FOREIGN KEY (parent_comment_id) REFERENCES post_comments (id) ON DELETE CASCADE;
ALTER TABLE post_comments ADD CONSTRAINT fk_post_comments_reply_to_user
    FOREIGN KEY (reply_to_user_id) REFERENCES users (id) ON DELETE SET NULL;

CREATE INDEX idx_post_comments_post_parent_created ON post_comments (post_id, parent_comment_id, created_at);
CREATE INDEX idx_post_comments_parent_created ON post_comments (parent_comment_id, created_at);
