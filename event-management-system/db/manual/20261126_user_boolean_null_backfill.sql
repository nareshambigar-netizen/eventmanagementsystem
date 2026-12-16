-- Data-preserving MySQL repair for primitive boolean/integer mappings.
-- There is no Flyway/Liquibase dependency in this project; this is a manual migration.
-- Back up first, stop the backend, select the EventSphere schema, and run this file.
-- It updates NULLs only, does not recreate tables, and leaves existing TRUE/FALSE values unchanged.

-- Confirm the mapped User columns before changing data. whatsapp_opt_in is required
-- by User.java; reset_attempt_count is repaired only if that newer column exists.
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND ((TABLE_NAME = 'users' AND COLUMN_NAME IN ('whatsapp_opt_in', 'reset_attempt_count'))
    OR (TABLE_NAME = 'email_delivery' AND COLUMN_NAME = 'attempts')
    OR (TABLE_NAME = 'media_asset' AND COLUMN_NAME = 'bytes'))
ORDER BY TABLE_NAME, COLUMN_NAME;

SELECT COUNT(*) AS user_count,
       SUM(whatsapp_opt_in = 0) AS whatsapp_false_count,
       SUM(whatsapp_opt_in = 1) AS whatsapp_true_count,
       SUM(whatsapp_opt_in IS NULL) AS whatsapp_null_count
FROM users;

-- Preserve consent and backfill only legacy NULL values.
UPDATE users SET whatsapp_opt_in = 0 WHERE whatsapp_opt_in IS NULL;
ALTER TABLE users
  MODIFY COLUMN whatsapp_opt_in TINYINT(1) NOT NULL DEFAULT 0;

-- Optional primitive integer columns: safely skip a table/column not yet deployed.
SET @reset_count_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'reset_attempt_count'
);
SET @repair_sql = IF(@reset_count_exists > 0,
  'UPDATE users SET reset_attempt_count = 0 WHERE reset_attempt_count IS NULL',
  'SELECT 1');
PREPARE repair_stmt FROM @repair_sql; EXECUTE repair_stmt; DEALLOCATE PREPARE repair_stmt;
SET @repair_sql = IF(@reset_count_exists > 0,
  'ALTER TABLE users MODIFY COLUMN reset_attempt_count INT NOT NULL DEFAULT 0',
  'SELECT 1');
PREPARE repair_stmt FROM @repair_sql; EXECUTE repair_stmt; DEALLOCATE PREPARE repair_stmt;

SET @email_attempts_exist = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'email_delivery' AND COLUMN_NAME = 'attempts'
);
SET @repair_sql = IF(@email_attempts_exist > 0,
  'UPDATE email_delivery SET attempts = 0 WHERE attempts IS NULL', 'SELECT 1');
PREPARE repair_stmt FROM @repair_sql; EXECUTE repair_stmt; DEALLOCATE PREPARE repair_stmt;
SET @repair_sql = IF(@email_attempts_exist > 0,
  'ALTER TABLE email_delivery MODIFY COLUMN attempts INT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE repair_stmt FROM @repair_sql; EXECUTE repair_stmt; DEALLOCATE PREPARE repair_stmt;

SET @asset_bytes_exist = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'media_asset' AND COLUMN_NAME = 'bytes'
);
SET @repair_sql = IF(@asset_bytes_exist > 0,
  'UPDATE media_asset SET bytes = 0 WHERE bytes IS NULL', 'SELECT 1');
PREPARE repair_stmt FROM @repair_sql; EXECUTE repair_stmt; DEALLOCATE PREPARE repair_stmt;
SET @repair_sql = IF(@asset_bytes_exist > 0,
  'ALTER TABLE media_asset MODIFY COLUMN bytes BIGINT NOT NULL DEFAULT 0', 'SELECT 1');
PREPARE repair_stmt FROM @repair_sql; EXECUTE repair_stmt; DEALLOCATE PREPARE repair_stmt;

-- Verify required consent values and all primitive-column nullability/defaults.
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND ((TABLE_NAME = 'users' AND COLUMN_NAME IN ('whatsapp_opt_in', 'reset_attempt_count'))
    OR (TABLE_NAME = 'email_delivery' AND COLUMN_NAME = 'attempts')
    OR (TABLE_NAME = 'media_asset' AND COLUMN_NAME = 'bytes'))
ORDER BY TABLE_NAME, COLUMN_NAME;

SELECT COUNT(*) AS user_count,
       SUM(whatsapp_opt_in = 0) AS whatsapp_false_count,
       SUM(whatsapp_opt_in = 1) AS whatsapp_true_count,
       SUM(whatsapp_opt_in IS NULL) AS whatsapp_null_count
FROM users;
