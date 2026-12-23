-- V6__drop_prep_time_from_menu_items.sql
-- remove prep_time_minutes column from menu_items

ALTER TABLE menu_items
    DROP COLUMN prep_time_minutes;
