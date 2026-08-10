ALTER TABLE `characters`
    ADD COLUMN `damageskin_active` INT(11) NOT NULL DEFAULT 0,
    ADD COLUMN `damageskin_owned` VARCHAR(1024) NOT NULL DEFAULT '';
