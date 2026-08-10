-- 手动执行（不动 Flyway）：beautystorage 表增加 anime_id 字段，支持动漫皮肤槽位保存/读取
-- 用 IF NOT EXISTS 风格（MySQL 不支持 ADD COLUMN IF NOT EXISTS，若已存在会报错，忽略即可）
ALTER TABLE beautystorage ADD COLUMN anime_id INT NOT NULL DEFAULT 0 COMMENT '动漫皮肤ID (slottype=3时使用)';
