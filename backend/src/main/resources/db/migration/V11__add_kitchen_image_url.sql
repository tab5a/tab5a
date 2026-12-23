-- V11__add_kitchen_image_url.sql
-- Adds optional cover image URL to kitchens for DISC-01 card previews

ALTER TABLE kitchens
    ADD COLUMN image_url VARCHAR(500) NULL AFTER bio;
