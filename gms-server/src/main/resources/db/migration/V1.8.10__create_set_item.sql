-- 套装配置表（DB 为最终加成来源，WZ 仅作为套装花名册/存在性校验）
CREATE TABLE IF NOT EXISTS `set_item`
(
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '自增ID',
    `set_id`        INT          NOT NULL COMMENT '套装ID（对应 WZ SetItemInfo 的 set 节点）',
    `set_name`      VARCHAR(255) NULL     DEFAULT NULL COMMENT '套装名',
    `complete_count` INT         NOT NULL DEFAULT 0 COMMENT '套装完整件数',
    `item_ids`      VARCHAR(1024) NULL    DEFAULT NULL COMMENT '部件 itemId 列表，逗号分隔',
    `enabled`       INT          NOT NULL DEFAULT 1 COMMENT '是否启用：0=禁用 1=启用',
    `sort_order`    INT          NOT NULL DEFAULT 0 COMMENT '排序',
    `remark`        VARCHAR(255) NULL     DEFAULT NULL COMMENT '备注',
    `tiers_json`    LONGTEXT      NULL     DEFAULT NULL COMMENT '各档位配置（JSON 数组，元素为 SetItemTierDTO）',
    `create_time`   DATETIME     NULL     DEFAULT NULL COMMENT '创建时间',
    `update_time`   DATETIME     NULL     DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uq_set_id` (`set_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;
