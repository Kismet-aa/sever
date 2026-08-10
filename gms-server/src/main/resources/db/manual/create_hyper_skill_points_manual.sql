-- 超技能点表（v1.10 jar 新引用，从旧备份恢复库时可能缺失）
-- 手动执行（不动 Flyway），IF NOT EXISTS 幂等，可反复执行

CREATE TABLE IF NOT EXISTS hyper_skill_points (
  character_id BIGINT       NOT NULL,
  points       INT          NOT NULL DEFAULT 0,
  updated_at   DATETIME     DEFAULT NULL,
  PRIMARY KEY (character_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='超技能点(hyper skill points)';
