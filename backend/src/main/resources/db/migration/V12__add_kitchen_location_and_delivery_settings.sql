-- V12__add_kitchen_location_and_delivery_settings.sql
-- KIT-01 (TAB-180): kitchen location and delivery pricing used to quote delivery fee and ETA.
-- latitude/longitude are private: they are never returned in customer-facing responses.
-- One column per statement so the H2 test database (MySQL mode) accepts it too.

ALTER TABLE kitchens ADD COLUMN latitude DECIMAL(9,6) NULL AFTER neighborhood_area;
ALTER TABLE kitchens ADD COLUMN longitude DECIMAL(9,6) NULL AFTER latitude;
ALTER TABLE kitchens ADD COLUMN base_delivery_fee DECIMAL(10,2) NOT NULL DEFAULT 15.00 AFTER longitude;
ALTER TABLE kitchens ADD COLUMN delivery_fee_per_km DECIMAL(10,2) NOT NULL DEFAULT 5.00 AFTER base_delivery_fee;
ALTER TABLE kitchens ADD COLUMN prep_time_minutes INT NOT NULL DEFAULT 30 AFTER delivery_fee_per_km;
ALTER TABLE kitchens ADD COLUMN max_delivery_km DECIMAL(5,2) NOT NULL DEFAULT 10.00 AFTER prep_time_minutes;
