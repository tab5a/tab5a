-- ORD-01 (TAB-297): kitchen availability.
-- availability_status is the vendor's own choice (OPEN / BUSY / CLOSED); busy_until ends a BUSY spell.
-- opens_at / closes_at are optional daily hours in Cairo time (closes_at may be after midnight).
-- Nothing updates these on a timer: the effective status is worked out on every read (KitchenAvailability).
-- One column per statement so the H2 test database (MySQL mode) accepts it too.

ALTER TABLE kitchens ADD COLUMN availability_status VARCHAR(10) NOT NULL DEFAULT 'OPEN' AFTER max_delivery_km;
ALTER TABLE kitchens ADD COLUMN busy_until TIMESTAMP(6) NULL AFTER availability_status;
ALTER TABLE kitchens ADD COLUMN opens_at TIME NULL AFTER busy_until;
ALTER TABLE kitchens ADD COLUMN closes_at TIME NULL AFTER opens_at;
