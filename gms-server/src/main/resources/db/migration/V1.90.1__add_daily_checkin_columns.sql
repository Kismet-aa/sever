-- 幂等：仅当三列都缺失才 ALTER（避免 out-of-order 补跑时 Duplicate column 1060）
SET @sql = IF(
    (SELECT COUNT(*) FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'characters'
       AND COLUMN_NAME IN ('checkinday','checkinclaimed','checkinlastclaim')) = 0,
    'ALTER TABLE `characters` ADD COLUMN `checkinday` INT(11) NOT NULL DEFAULT 0, ADD COLUMN `checkinclaimed` INT(11) NOT NULL DEFAULT 0, ADD COLUMN `checkinlastclaim` BIGINT(20) NOT NULL DEFAULT 0',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
