-- V2__add_user_name.sql
-- AUTH-06: users now carry a display name (replaces the old username idea)

ALTER TABLE users
    ADD COLUMN name VARCHAR(100) NOT NULL DEFAULT '' AFTER email;
