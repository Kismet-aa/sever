-- 移除 6 戒指扩展槽实验字段 (已废弃, 客户端与服务端代码均已回退)
-- 按约定手动执行, 不进 Flyway migration
ALTER TABLE characters DROP COLUMN IF EXISTS ring_slots_extra;
