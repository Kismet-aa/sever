-- ============================================================
-- 手动补建：伤害皮肤两列（characters.damageskin_active / damageskin_owned）
-- 用途：当 Flyway V1.90.3 未被执行（jar 未带上脚本 / 历史记录被清理后未重跑）时手动补建
-- 特点：逐列判断，幂等；已存在的列不会重复添加，不会报 1060
-- 执行：在 beidou 库上直接整段执行
-- ============================================================

DROP PROCEDURE IF EXISTS manual_add_damageskin_cols;
DELIMITER $$
CREATE PROCEDURE manual_add_damageskin_cols()
BEGIN
    IF (SELECT COUNT(*) FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'characters'
          AND COLUMN_NAME = 'damageskin_active') = 0 THEN
        ALTER TABLE `characters`
            ADD COLUMN `damageskin_active` INT(11) NOT NULL DEFAULT 0;
    END IF;

    IF (SELECT COUNT(*) FROM information_schema.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'characters'
          AND COLUMN_NAME = 'damageskin_owned') = 0 THEN
        ALTER TABLE `characters`
            ADD COLUMN `damageskin_owned` VARCHAR(1024) NOT NULL DEFAULT '';
    END IF;
END$$
DELIMITER ;

CALL manual_add_damageskin_cols();
DROP PROCEDURE IF EXISTS manual_add_damageskin_cols;

-- 校验：应返回两行
SHOW COLUMNS FROM `characters` LIKE 'damageskin%';
