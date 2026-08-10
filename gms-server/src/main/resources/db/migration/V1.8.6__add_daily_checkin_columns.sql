ALTER TABLE `characters`
    ADD COLUMN `checkinday` INT(11) NOT NULL DEFAULT 0,
    ADD COLUMN `checkinclaimed` INT(11) NOT NULL DEFAULT 0,
    ADD COLUMN `checkinlastclaim` BIGINT(20) NOT NULL DEFAULT 0;
