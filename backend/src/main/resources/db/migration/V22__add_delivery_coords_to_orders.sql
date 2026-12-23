-- One column per statement so the H2 test database (MySQL mode) accepts it too.
-- Split on 2026-12-18 (same effect on MySQL); FlywayChecksumRealignment updates the stored checksum.
ALTER TABLE orders ADD COLUMN delivery_lat DOUBLE NULL;
ALTER TABLE orders ADD COLUMN delivery_lng DOUBLE NULL;
