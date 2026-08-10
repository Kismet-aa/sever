-- ============================================================
-- 合并上游版本后的 Flyway 历史修正脚本
-- ============================================================
-- 背景：
--   自定义迁移原本占用 V1.8.6 / V1.8.7 / V1.8.8 / V1.8.9 / V1.8.10，
--   与上游同版本号但内容不同，会导致 Flyway 校验失败（checksum 不匹配）。
--   合并后已将自定义迁移统一重编号到 V1.90.x 号段。
--
-- 版本号对照：
--   V1.8.6  add_daily_checkin_columns   ->  V1.90.1
--   V1.8.7  create_beauty               ->  V1.90.2
--   V1.8.8  add_damage_skin_columns     ->  V1.90.3
--   V1.8.9  create_daily_checkin_reward ->  V1.90.4
--   V1.8.10 create_set_item             ->  V1.90.5
--
-- 适用场景：
--   仅当你的数据库【曾经用旧编号执行过】这些自定义迁移时才需要执行。
--   全新数据库无需执行本脚本。
--
-- 注意：
--   1. 当前 application.yml 中 flyway.enabled = false，默认不会自动执行迁移。
--      若你保持关闭状态，本脚本可暂不执行。
--   2. 执行前请务必备份数据库。
--   3. 请逐段执行并核对结果，不要整个文件盲目运行。
-- ============================================================


-- ------------------------------------------------------------
-- 步骤 1：查看当前历史记录（先看，不改）
-- ------------------------------------------------------------
SELECT installed_rank, version, description, script, success
FROM flyway_schema_history
WHERE version IN ('1.8.6', '1.8.7', '1.8.8', '1.8.9', '1.8.10')
ORDER BY installed_rank;

-- 判断依据：
--   若 description 显示 daily_checkin / beauty / damage_skin / set_item
--     -> 这是自定义迁移，需要执行步骤 2 重编号
--   若 description 显示 festival_of_lights / buddies / npcs_scriptable
--     -> 这是上游迁移，无需处理，跳过本脚本


-- ------------------------------------------------------------
-- 步骤 2：将旧编号更新为新编号（确认步骤 1 结果后再执行）
-- ------------------------------------------------------------
UPDATE flyway_schema_history
SET version = '1.90.1',
    script  = 'V1.90.1__add_daily_checkin_columns.sql'
WHERE version = '1.8.6'
  AND script LIKE '%daily_checkin_columns%';

UPDATE flyway_schema_history
SET version = '1.90.2',
    script  = 'V1.90.2__create_beauty.sql'
WHERE version = '1.8.7'
  AND script LIKE '%create_beauty%';

UPDATE flyway_schema_history
SET version = '1.90.3',
    script  = 'V1.90.3__add_damage_skin_columns.sql'
WHERE version = '1.8.8'
  AND script LIKE '%damage_skin_columns%';

UPDATE flyway_schema_history
SET version = '1.90.4',
    script  = 'V1.90.4__create_daily_checkin_reward.sql'
WHERE version = '1.8.9'
  AND script LIKE '%daily_checkin_reward%';

UPDATE flyway_schema_history
SET version = '1.90.5',
    script  = 'V1.90.5__create_set_item.sql'
WHERE version = '1.8.10'
  AND script LIKE '%create_set_item%';


-- ------------------------------------------------------------
-- 步骤 3：校验结果
-- ------------------------------------------------------------
SELECT installed_rank, version, description, script, success
FROM flyway_schema_history
WHERE version LIKE '1.90.%'
ORDER BY version;

-- 预期：应看到 1.90.1 ~ 1.90.5 共 5 条记录（取决于你实际执行过几个）


-- ------------------------------------------------------------
-- 步骤 4：修正 checksum（仅在启用 Flyway 后仍报校验错误时执行）
-- ------------------------------------------------------------
-- Flyway 会校验脚本内容哈希。若脚本内容未改动、仅改了文件名，
-- checksum 不变，通常无需处理。
-- 若确实报 checksum 不匹配，可将对应记录置空让 Flyway 重新登记：
--
-- UPDATE flyway_schema_history SET checksum = NULL WHERE version LIKE '1.90.%';
--
-- 或在 application.yml 中临时设置：
--   spring.flyway.validate-on-migrate: false
-- 启动一次让其自动修复后再改回 true。
