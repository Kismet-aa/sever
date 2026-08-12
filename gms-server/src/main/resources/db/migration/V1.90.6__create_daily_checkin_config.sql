-- 每日签到总配置（是否上架）
CREATE TABLE IF NOT EXISTS `daily_checkin_config`
(
    `id`         INT      NOT NULL AUTO_INCREMENT COMMENT '自增ID',
    `published`  TINYINT  NOT NULL DEFAULT 0 COMMENT '是否已上架(1=已上架 0=未上架)',
    `updated_at` DATETIME NULL     DEFAULT NULL COMMENT '最近上架/下架时间',
    PRIMARY KEY (`id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;
