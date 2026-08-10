-- =============================================================
-- 手动创建套装配置表 set_item
-- 适用场景：Flyway 未成功建出该表（库从旧备份恢复、
--           flyway_schema_history 已标记 1.8.10 成功但实际表缺失等）。
-- 用法：在 beidou 库上直接执行本文件。幂等安全（IF NOT EXISTS）。
-- 注意：本文件为"手动执行版"，不再走 Flyway 升级方案。
-- =============================================================

CREATE TABLE IF NOT EXISTS `set_item`
(
    `id`             BIGINT        NOT NULL AUTO_INCREMENT COMMENT '自增ID',
    `set_id`         INT           NOT NULL COMMENT '套装ID（对应 WZ SetItemInfo 的 set 节点）',
    `set_name`       VARCHAR(255)  NULL     DEFAULT NULL COMMENT '套装名',
    `complete_count` INT           NOT NULL DEFAULT 0 COMMENT '套装完整件数',
    `item_ids`       VARCHAR(1024) NULL     DEFAULT NULL COMMENT '部件 itemId 列表，逗号分隔',
    `enabled`        INT           NOT NULL DEFAULT 1 COMMENT '是否启用：0=禁用 1=启用',
    `sort_order`     INT           NOT NULL DEFAULT 0 COMMENT '排序',
    `remark`         VARCHAR(255)  NULL     DEFAULT NULL COMMENT '备注',
    `tiers_json`     LONGTEXT       NULL     DEFAULT NULL COMMENT '各档位配置（JSON 数组，元素为 SetItemTierDTO）',
    `create_time`    DATETIME      NULL     DEFAULT NULL COMMENT '创建时间',
    `update_time`    DATETIME      NULL     DEFAULT NULL COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uq_set_id` (`set_id`)
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_general_ci ROW_FORMAT = Dynamic;


-- =============================================================
-- （可选）flyway_schema_history 校正
-- 仅当满足以下全部条件时才执行，否则请勿执行：
--   1) flyway_schema_history 里已有 1.8.10 且 success=1 的记录；
--   2) 但 set_item 表当时实际未建出来（即这条记录是"虚假成功"）。
-- 删除后，下次服务端启动会经由上面的 IF NOT EXISTS 重新认领本表，
-- 不会与已存在的表冲突。
-- =============================================================
-- DELETE FROM `flyway_schema_history`
-- WHERE `version` = '1.8.10' AND `success` = 1;
