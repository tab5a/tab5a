-- V33__drop_deleted_at_from_posts_and_comments.sql
-- PR #59 switches community posts and comments to hard-delete.
-- V24__create_community_feed_schema.sql is left immutable to avoid Flyway checksum mismatches.
-- One ALTER TABLE per statement for H2 MySQL-mode compatibility.

ALTER TABLE posts DROP COLUMN deleted_at;
ALTER TABLE post_comments DROP COLUMN deleted_at;
