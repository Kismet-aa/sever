-- 每日签到奖励配置（每一天一条，day 1..28）
CREATE TABLE IF NOT EXISTS `daily_checkin_reward`
(
    `id`           INT          NOT NULL AUTO_INCREMENT COMMENT '自增ID',
    `day`          INT          NOT NULL COMMENT '签到天数（1..28）',
    `icon_item_id` INT          NOT NULL DEFAULT 0 COMMENT '该天在客户端显示的图标物品ID',
    `mesos`        INT          NOT NULL DEFAULT 0 COMMENT '签到发放的金币数',
    `slot_type`    INT          NOT NULL DEFAULT 0 COMMENT '扩容栏位类型 0=无 1=Equip 2=Use 3=Set-up 4=Etc 5=Cash',
    `slot_count`   INT          NOT NULL DEFAULT 0 COMMENT '扩容栏位数量',
    `comment`      VARCHAR(255) NULL     DEFAULT NULL COMMENT '备注',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uq_day` (`day`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;

-- 每日签到奖励明细（每一天可发放多个物品）
CREATE TABLE IF NOT EXISTS `daily_checkin_reward_grant`
(
    `id`          INT          NOT NULL AUTO_INCREMENT COMMENT '自增ID',
    `reward_id`   INT          NOT NULL COMMENT '关联 daily_checkin_reward.id',
    `item_id`     INT          NOT NULL COMMENT '物品ID',
    `quantity`    INT          NOT NULL DEFAULT 1 COMMENT '数量',
    `expire_days` INT          NOT NULL DEFAULT 0 COMMENT '过期天数 0=永久',
    `order_num`   INT          NOT NULL DEFAULT 0 COMMENT '排序',
    PRIMARY KEY (`id`),
    KEY `reward_id` (`reward_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;
