-- 幂等：仅当 damageskin_active / damageskin_owned 两列都缺失才 ALTER（避免 out-of-order 补跑时 1060）
-- 用存储过程包裹，规避 Flyway 对动态 SQL 中转义引号('''''')的解析错误
DROP PROCEDURE IF EXISTS mig_1903;
DELIMITER $$
CREATE PROCEDURE mig_1903()
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'characters'
          AND COLUMN_NAME IN ('damageskin_active', 'damageskin_owned')) < 2 THEN
        ALTER TABLE `characters`
            ADD COLUMN `damageskin_active` INT(11) NOT NULL DEFAULT 0,
            ADD COLUMN `damageskin_owned` VARCHAR(1024) NOT NULL DEFAULT '';
    END IF;
END$$
DELIMITER ;
CALL mig_1903();
DROP PROCEDURE IF EXISTS mig_1903;
