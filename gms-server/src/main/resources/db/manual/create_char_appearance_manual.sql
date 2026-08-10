-- 外观覆盖表：动漫皮肤(帽槽覆盖全身) + 伤害皮肤，统一存储一张表
-- 手动执行（不动 Flyway）：用户库常从旧备份恢复，Flyway 可能误判已执行
-- 用 IF NOT EXISTS 保证幂等，可反复执行

CREATE TABLE IF NOT EXISTS char_appearance (
  char_id           INT NOT NULL,
  anime_cap_overlay INT NOT NULL DEFAULT 0 COMMENT '动漫皮肤覆盖(帽槽), 0=无',
  damage_skin       INT NOT NULL DEFAULT 0 COMMENT '伤害皮肤, 0=默认',
  PRIMARY KEY (char_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色外观覆盖设置(动漫皮肤/伤害皮肤)';
