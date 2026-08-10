-- 装备查看权限开关（allow_view_equip）
-- true=允许其他玩家查看本角色装备详情（含增强属性）
-- false=别人只能看到带了什么装备，看不到具体属性
-- 默认 1（允许）
ALTER TABLE characters ADD COLUMN IF NOT EXISTS allow_view_equip TINYINT(1) NOT NULL DEFAULT 1;
