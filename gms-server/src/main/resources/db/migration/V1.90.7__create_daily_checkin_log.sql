-- 每日签到领取日志
CREATE TABLE IF NOT EXISTS `daily_checkin_log`
(
    `id`         BIGINT   NOT NULL AUTO_INCREMENT COMMENT '自增ID',
    `char_id`    INT      NULL     DEFAULT NULL COMMENT '角色ID',
    `char_name`  VARCHAR(64) NULL  DEFAULT NULL COMMENT '角色名',
    `ip`         VARCHAR(64) NULL  DEFAULT NULL COMMENT '领取IP',
    `day`        INT      NULL     DEFAULT NULL COMMENT '第几天',
    `cycle`      INT      NULL     DEFAULT NULL COMMENT '周期',
    `claim_time` DATETIME NULL     DEFAULT NULL COMMENT '领取时间',
    PRIMARY KEY (`id`),
    KEY `idx_char` (`char_id`),
    KEY `idx_claim` (`claim_time`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;
