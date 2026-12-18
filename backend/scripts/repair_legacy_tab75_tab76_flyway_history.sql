-- One-time recovery for databases where TAB-75/TAB-76 migrations were applied
-- under V32/V33/V34 before develop reserved those versions.
--
-- Back up the target database first and test on a restored copy. This changes
-- Flyway history only; the backend will apply any missing migrations afterward.
-- The old V33 reset kitchen rating aggregates when it ran. This script neither
-- repeats that update nor reconstructs any values it may have reset.

DELIMITER //

DROP PROCEDURE IF EXISTS repair_legacy_tab75_tab76_flyway_history//

CREATE PROCEDURE repair_legacy_tab75_tab76_flyway_history()
BEGIN
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    IF DATABASE() IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Select the target database before running this recovery.';
    END IF;

    IF (SELECT COUNT(*) FROM flyway_schema_history WHERE version IN ('37', '38', '39')) <> 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Target already has V37/V38/V39 history; refusing recovery.';
    END IF;

    IF (
        SELECT COUNT(*)
        FROM flyway_schema_history
        WHERE success = 1
          AND (
              (version = '32' AND description = 'create customer kitchen complaints' AND checksum = 291968317)
              OR (version = '33' AND description = 'create kitchen reviews' AND checksum = -573092330)
              OR (version = '34' AND description = 'create vendor support requests' AND checksum = 1999222275)
          )
    ) <> 3 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Legacy V32/V33/V34 history does not match expected TAB-75/TAB-76 state.';
    END IF;

    IF (
        SELECT COUNT(*)
        FROM information_schema.tables
        WHERE table_schema = DATABASE()
          AND table_name IN ('customer_kitchen_complaints', 'kitchen_reviews', 'vendor_support_requests')
    ) <> 3 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Expected TAB-75/TAB-76 tables are missing; refusing recovery.';
    END IF;

    IF (
        SELECT COUNT(*)
        FROM information_schema.columns
        WHERE table_schema = DATABASE()
          AND table_name = 'kitchen_reviews'
          AND column_name IN ('id', 'kitchen_id', 'customer_id', 'order_id', 'rating', 'review_text', 'created_at', 'updated_at')
    ) <> 8 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Kitchen review table shape is unexpected; refusing recovery.';
    END IF;

    START TRANSACTION;

    UPDATE flyway_schema_history
    SET version = '37', checksum = 291968317
    WHERE version = '32' AND description = 'create customer kitchen complaints'
      AND checksum = 291968317 AND success = 1;
    IF ROW_COUNT() <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Could not move the legacy complaint migration record.';
    END IF;

    UPDATE flyway_schema_history
    SET version = '38', checksum = 1132371512
    WHERE version = '33' AND description = 'create kitchen reviews'
      AND checksum = -573092330 AND success = 1;
    IF ROW_COUNT() <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Could not move the legacy kitchen review migration record.';
    END IF;

    UPDATE flyway_schema_history
    SET version = '39', checksum = 1999222275
    WHERE version = '34' AND description = 'create vendor support requests'
      AND checksum = 1999222275 AND success = 1;
    IF ROW_COUNT() <> 1 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Could not move the legacy vendor support migration record.';
    END IF;

    COMMIT;
END//

DELIMITER ;

CALL repair_legacy_tab75_tab76_flyway_history();
DROP PROCEDURE repair_legacy_tab75_tab76_flyway_history;
