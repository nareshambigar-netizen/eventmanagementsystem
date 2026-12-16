-- Run once in MySQL Workbench against the event_management schema before
-- starting the updated application. Back up the database first.

-- Preserve existing college/user links while replacing the old code-based key.
SET @legacy_fk = (
  SELECT CONSTRAINT_NAME
  FROM information_schema.KEY_COLUMN_USAGE
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'users'
    AND COLUMN_NAME = 'kcet_code'
    AND REFERENCED_TABLE_NAME = 'college'
  LIMIT 1
);
SET @drop_fk_sql = IF(@legacy_fk IS NULL, 'SELECT 1',
  CONCAT('ALTER TABLE users DROP FOREIGN KEY `', REPLACE(@legacy_fk, '`', '``'), '`'));
PREPARE drop_fk_stmt FROM @drop_fk_sql;
EXECUTE drop_fk_stmt;
DEALLOCATE PREPARE drop_fk_stmt;

ALTER TABLE college
  ADD COLUMN college_id BIGINT NOT NULL AUTO_INCREMENT UNIQUE FIRST,
  ADD COLUMN college_type VARCHAR(80) NOT NULL DEFAULT 'Engineering';

ALTER TABLE users ADD COLUMN college_id BIGINT NULL;
UPDATE users u
JOIN college c ON c.kcet_code = u.kcet_code
SET u.college_id = c.college_id;

ALTER TABLE users DROP COLUMN kcet_code;
ALTER TABLE users ADD CONSTRAINT fk_users_college_id
  FOREIGN KEY (college_id) REFERENCES college(college_id);

ALTER TABLE college DROP PRIMARY KEY, ADD PRIMARY KEY (college_id);
ALTER TABLE college DROP COLUMN kcet_code;

ALTER TABLE organizer ADD COLUMN user_id BIGINT NULL UNIQUE;
ALTER TABLE organizer ADD CONSTRAINT fk_organizer_user
  FOREIGN KEY (user_id) REFERENCES users(user_id);

ALTER TABLE event ADD COLUMN approval_status VARCHAR(24) NOT NULL DEFAULT 'APPROVED';
ALTER TABLE event ADD COLUMN approval_note VARCHAR(1000) NULL;

CREATE INDEX idx_event_approval_status ON event(approval_status);
