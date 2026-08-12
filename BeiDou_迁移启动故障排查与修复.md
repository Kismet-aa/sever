# BeiDou-Server 1.12-x64 迁移启动故障排查与修复

> 环境：Windows / jdk-21.0.11 / MySQL 8.0.39 / Spring Boot 3.2.3 / Flyway 9.22.3
> 场景：将 1.10 的数据库与 WZ 资源迁移到 `BeiDou-Server-1.12-x64`，仅替换 `BeiDou.jar` 后启动失败。

---

## 一、问题现象（按发生顺序）

| 阶段 | 现象 |
|------|------|
| 1. 首次启动 | 报错 `SQL Error 1060: Duplicate column name 'checkinday'`，迁移脚本 `V1.90.1` 失败，服务器起不来 |
| 2. 清理 Flyway 脏记录后 | 报 `Schema beidou contains a failed migration to version 1.90.1`，仍起不来 |
| 3. 重新启动成功 | 但客户端登录后卡在选人界面 / 看不到角色 |
| 4. 查看日志 | `NullPointerException` 在 `ItemInformationProvider.canWearEquipment`，根因 `getEquipStats(id)` 返回 `null` |
| 5. 最终 | 补齐 1.10 的 WZ 资源后，客户端可正常进入游戏 |

---

## 二、根因分析（精确到 SQL / 代码级别）

### 根因 A：Flyway 迁移脚本 V1.90.1 非幂等（导致启动失败）

**SQL 错误**
```text
ERROR 1060 (42S21): Duplicate column name 'checkinday'
SQL State: 42S21   Error Code: 1060
```

**脚本原写法（非幂等）**
```sql
-- V1.90.1__add_daily_checkin_columns.sql （原版）
ALTER TABLE characters ADD COLUMN checkinday INT(11) NOT NULL DEFAULT 0;
ALTER TABLE characters ADD COLUMN checkinclaimed INT(11) NOT NULL DEFAULT 0;
ALTER TABLE characters ADD COLUMN checkinlastclaim BIGINT(20) NOT NULL DEFAULT 0;
```

由于 `spring.flyway.out-of-order: true`，迁移会补跑历史脚本。当 `characters` 表已存在这些列时，裸 `ALTER TABLE ... ADD COLUMN` 直接报 1060。

**Flyway 副作用**：该次执行虽实际把列加上了，但 Flyway 在 `flyway_schema_history` 中写入了 `success = 0`（failed）记录。后续每次启动，Flyway 检测到 `failed migration to version 1.90.1` 即中止，**所以即使改了脚本，旧脏记录不清除仍起不来**。

### 根因 B：1.12-x64 的 WZ 资源缺失老角色所需装备（导致进不去游戏）

**Java 堆栈关键行**
```text
java.lang.NullPointerException: Cannot invoke "java.util.Map.get(Object)"
because the return value of "org.gms.server.ItemInformationProvider.getEquipStats(int)" is null
    at ItemInformationProvider.canWearEquipment(ItemInformationProvider.java:1917)
    at PacketCreator.addCharEquips(PacketCreator.java:302)
    at PacketCreator.getCharList(...)
```

**代码根因**（`ItemInformationProvider.java`）
```java
public Map<String, Integer> getEquipStats(int itemId) {
    if (equipStatsCache.containsKey(itemId)) return equipStatsCache.get(itemId);
    Data item = getItemData(itemId);
    if (item == null) return null;          // ← WZ 中找不到装备时返回 null
    ...
}
```
调用处 `getEquipStats(id).get("reqDEX")` 未做 null 保护 → NPE，导致整个角色列表封包发不出去。

**数据层面的根因**：数据库角色是从 1.10 迁过来的，身上穿着老版本装备（如 `1012191` 脸饰）。但 1.12-x64 自带的 `wz/` 只有 23024 个 xml，是 1.10（62106 个 xml）的**子集**，缺失 39082 个文件，其中就包含这些老装备的 `Character.wz/.../*.img.xml`。服务端在 WZ 里查不到该装备 → `getEquipStats` 返回 null → NPE。

**佐证**：启动日志中 `SetItemManager] SetItemInfo.img not found in WZ/Etc`，对应中文 WZ 里也缺 `wz-zh-CN/Etc.wz/SetItemInfo.img.xml`（1.10 有、1.12 无）。

### 根因 C：GitHub 推送被 token 权限拒绝（部署侧，非运行故障）

```text
! [remote rejected] mine -> master (refusing to allow a Personal Access Token
to create or update workflow `.github/workflows/ai-pr-review.yml` without `workflow` scope)
```
个人访问令牌（PAT）缺少 `workflow` scope，无法推送含 GitHub Actions 工作流文件的仓库。

---

## 三、修复方案

### 修复 1：迁移脚本改为幂等（源码，已改）

文件：`gms-server/src/main/resources/db/migration/V1.90.1__add_daily_checkin_columns.sql`
```sql
-- 幂等：仅当三列都不存在时才 ALTER
SET @c1 := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'characters' AND COLUMN_NAME = 'checkinday');
SET @c2 := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'characters' AND COLUMN_NAME = 'checkinclaimed');
SET @c3 := (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'characters' AND COLUMN_NAME = 'checkinlastclaim');
SET @sql := IF(@c1 = 0 AND @c2 = 0 AND @c3 = 0,
    'ALTER TABLE `characters` ADD COLUMN `checkinday` INT(11) NOT NULL DEFAULT 0, ADD COLUMN `checkinclaimed` INT(11) NOT NULL DEFAULT 0, ADD COLUMN `checkinlastclaim` BIGINT(20) NOT NULL DEFAULT 0',
    'SELECT 1');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;
```

同法修改 `V1.90.3__add_damage_skin_columns.sql`（判断 `damageskin_active` / `damageskin_owned` 是否存在再 ALTER）。
`V1.90.2/4/5/6/7` 本就是 `CREATE TABLE IF NOT EXISTS`，天然幂等，无需改。

### 修复 2：清除 Flyway 脏记录（SQL，已执行）

```sql
USE beidou;
DELETE FROM flyway_schema_history WHERE version = '1.90.1';
```
执行后 `SELECT version, success FROM flyway_schema_history` 已全部为 `success=1`，无失败记录。

### 修复 3：补齐 WZ 资源（数据搬运，已执行）

- 从 `BeiDou-Server-1.10/wz/` **增量复制** 39083 个 1.12 缺失的 xml 到 `BeiDou-Server-1.12-x64/wz/`
（先备份原 wz 到 `wz_backup_before_wzmerge`）
- 从 `BeiDou-Server-1.10/wz-zh-CN/` 补齐 2 个缺失文件：
  - `Skill.img.xml`
  - `Etc.wz/SetItemInfo.img.xml`（消除 `SetItemInfo.img not found` 警告）
（先备份原 wz-zh-CN 到 `wz-zh-CN_backup_before_merge`）

> 关键：1.12 的 `wz/` 是 1.10 的纯子集（1.12 有、1.10 无的文件数 = 0），因此增量复制不会覆盖 1.12 特有内容，安全。

### 修复 4（可选、推荐）：代码层 null 容错

若担心未来仍有 WZ 缺失装备导致 NPE，建议在 `getEquipStats` 返回 null 处改为返回全 0 默认 Map：
```java
if (item == null) {
    Map<String,Integer> empty = new LinkedHashMap<>();
    // 填充 reqDEX/reqSTR/... 全 0
    return empty;
}
```
这样即使 WZ 缺数据也不会让整个角色列表崩溃。

### 修复 5：GitHub 推送权限（部署侧）

重新生成 PAT 时勾选 `workflow` scope（除 `repo` 外），再推送：
```bash
git push https://Kismet-aa:<TOKEN>@github.com/Kismet-aa/beidou-server mine:master
```

---

## 四、验证结果

| 验证项 | 结果 |
|--------|------|
| `flyway_schema_history` 失败记录 | 已清除，全为 success=1 |
| `accounts` / `characters` 数据 | 未丢失（accounts=9, characters=16，仅删元数据表记录） |
| `wz/Character.wz/Accessory/01012191.img.xml` | 已从 1.10 补齐 |
| 客户端登录 + 选人 + 进游戏 | ✅ 正常 |
| `SetItemInfo.img not found` 警告 | 已随中文 WZ 补齐消除 |

---

## 五、已提交到 Git 的改动（本地 commit 完成，待 push）

- `gms-server/pom.xml`：打包时将 `gms-ui/dist` 复制进 jar 的 `static` 目录
- `V1.90.1` / `V1.90.3`：迁移脚本幂等化
- `V1.90.6` / `V1.90.7`：新增每日签到配置/日志表迁移脚本

提交信息：
```
fix: make Flyway migrations idempotent (V1.90.1/V1.90.3) and add daily checkin tables; bundle gms-ui dist into jar
```
