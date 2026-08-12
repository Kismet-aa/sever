package org.gms.server;

import com.alibaba.fastjson2.JSON;
import org.gms.client.Character;
import org.gms.client.Skill;
import org.gms.client.SkillFactory;
import org.gms.client.inventory.Item;
import org.gms.client.inventory.InventoryType;
import org.gms.dao.entity.SetItemDO;
import org.gms.dao.mapper.SetItemMapper;
import org.gms.manager.ServerManager;
import org.gms.model.dto.SetItemSkillDTO;
import org.gms.model.dto.SetItemTierDTO;
import org.gms.provider.Data;
import org.gms.provider.DataProvider;
import org.gms.provider.DataProviderFactory;
import org.gms.provider.DataTool;
import org.gms.provider.wz.DataType;
import org.gms.net.server.Server;
import org.gms.net.server.world.World;
import org.gms.provider.wz.WZFiles;
import org.gms.util.PacketCreator;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SetItemManager {

    // 物品ID -> 套装ID
    private static final Map<Integer, Integer> itemToSet = new HashMap<>();
    // 套装ID -> (件数 -> 加成)
    private static final Map<Integer, Map<Integer, SetBonus>> setBonuses = new HashMap<>();
    // WZ 花名册中实际存在的套装ID（DB 套装仅当其 set_id 在此集合中才生效）
    private static Set<Integer> validWzSetIds = new HashSet<>();
    // 最近一次 reload 的告警（如：DB 套装无 WZ  backing 被跳过）
    private static List<String> lastReloadWarnings = new ArrayList<>();

    // 容错解析 incDamage（最终伤害百分比）。与 XML 解析逻辑对齐：
    // 节点为数字时直接取；为说明文字（如 "最终伤害+5%"、"+5%"、"5%"）时提取其中的整数。
    // 节点不存在或无法解析时返回 0，绝不抛异常（避免整个套装加载中断）。
    // 必须在 static{} 块之前初始化，否则 static 初始化期调用 parseIncDamage 时该常量为 null。
    private static final Pattern FINAL_DAMAGE_NUM = Pattern.compile("[+-]?\\d+");

    static {
        loadFromWz();
        loadFromDb();
        dumpStartupDiag();
    }

    /**
     * 诊断：启动期打印服务端已知 setId 全集（WZ 花名册 + DB 生效表），
     * 供排查「B 客户端原生查 setId 表返回 NULL」时与 B 客户端 WZ 比对缺哪个。
     */
    private static void dumpStartupDiag() {
        try {
            List<Integer> wzList = new ArrayList<>(validWzSetIds);
            Collections.sort(wzList);
            List<Integer> enabledList = new ArrayList<>(setBonuses.keySet());
            Collections.sort(enabledList);
            System.out.println("[SetItemDiag] ===== 套装 setId 全集（服务端 WZ 花名册，共 " + wzList.size() + " 个）=====");
            System.out.println("[SetItemDiag] validWzSetIds=" + wzList);
            System.out.println("[SetItemDiag] 生效(DB) setId 共 " + enabledList.size() + " 个：enabledSetIds=" + enabledList);
            if (!lastReloadWarnings.isEmpty()) {
                System.out.println("[SetItemDiag] 加载告警(" + lastReloadWarnings.size() + ")：");
                for (String w : lastReloadWarnings) System.out.println("[SetItemDiag]   - " + w);
            }
        } catch (Throwable t) {
            System.err.println("[SetItemDiag] dumpStartupDiag failed: " + t.getMessage());
        }
    }

    private static int parseIncDamage(Data tier) {
        if (tier == null) {
            return 0;
        }
        Data d = tier.getChildByPath("incDamage");
        if (d == null) {
            return 0;
        }
        if (d.getType() == DataType.STRING) {
            String s = DataTool.getString(d, "");
            if (s == null || s.isBlank()) {
                return 0;
            }
            Matcher m = FINAL_DAMAGE_NUM.matcher(s.trim());
            if (m.find()) {
                try {
                    return Integer.parseInt(m.group());
                } catch (NumberFormatException ignored) {
                    return 0;
                }
            }
            return 0;
        }
        return DataTool.getInt(d, 0);
    }

    /**
     * 从 Etc/SetItemInfo.img（wz-zh-CN/Etc.wz/SetItemInfo.img.xml，语言目录优先）加载套装花名册。
     * 仅用于构建 itemToSet 映射与 validWzSetIds 集合（WZ 仅作花名册/显示，不加属性）。
     */
    private static void loadFromWz() {
        try {
            DataProvider etcProvider = DataProviderFactory.getDataProvider(WZFiles.ETC);
            if (etcProvider == null) {
                System.err.println("[SetItemManager] Etc DataProvider is null, no sets loaded.");
                return;
            }
            Data root = etcProvider.getData("SetItemInfo.img");
            if (root == null) {
                System.err.println("[SetItemManager] SetItemInfo.img not found in WZ/Etc, no sets loaded.");
                return;
            }
            for (Data setEntry : root.getChildren()) {
                try {
                    int setId = Integer.parseInt(setEntry.getName());
                    validWzSetIds.add(setId);
                    String setName = DataTool.getString("setItemName", setEntry, "");
                    int completeCount = DataTool.getIntConvert("completeCount", setEntry, 0);

                    Data itemIdNode = setEntry.getChildByPath("ItemID");
                    if (itemIdNode == null) {
                        System.err.println("[SetItemManager] Set " + setId + " has no ItemID node, skipping.");
                        continue;
                    }

                    List<Integer> itemIdList = new ArrayList<>();
                    for (Data itemEntry : itemIdNode.getChildren()) {
                        itemIdList.add(DataTool.getInt(itemEntry));
                    }
                    int[] itemIds = itemIdList.stream().mapToInt(i -> i).toArray();

                    Data effectNode = setEntry.getChildByPath("Effect");
                    List<SetBonus> bonuses = new ArrayList<>();
                    if (effectNode != null) {
                        for (Data tier : effectNode.getChildren()) {
                            int requiredCount = Integer.parseInt(tier.getName());
                            SetBonus bonus = new SetBonus(requiredCount);
                            bonus.str = DataTool.getIntConvert("incSTR", tier, 0);
                            bonus.dex = DataTool.getIntConvert("incDEX", tier, 0);
                            bonus.int_ = DataTool.getIntConvert("incINT", tier, 0);
                            bonus.luk = DataTool.getIntConvert("incLUK", tier, 0);
                            bonus.pad = DataTool.getIntConvert("incPAD", tier, 0);
                            bonus.mad = DataTool.getIntConvert("incMAD", tier, 0);
                            bonus.pdd = DataTool.getIntConvert("incPDD", tier, 0);
                            bonus.mdd = DataTool.getIntConvert("incMDD", tier, 0);
                            bonus.acc = DataTool.getIntConvert("incACC", tier, 0);
                            bonus.eva = DataTool.getIntConvert("incEVA", tier, 0);
                            bonus.speed = DataTool.getIntConvert("incSpeed", tier, 0);
                            bonus.jump = DataTool.getIntConvert("incJump", tier, 0);
                            bonus.maxHp = DataTool.getIntConvert("incMHP", tier, 0);
                            bonus.maxMp = DataTool.getIntConvert("incMMP", tier, 0);
                            bonus.finalDamagePercent = parseIncDamage(tier);
                            bonus.damageSkinId = DataTool.getIntConvert("damageSkin", tier, 0);

                            // 技能加成子节点
                            Data skillNode = tier.getChildByPath("Skill");
                            if (skillNode != null) {
                                for (Data skillEntry : skillNode.getChildren()) {
                                    int skillId = DataTool.getIntConvert("id", skillEntry, 0);
                                    int level = DataTool.getIntConvert("level", skillEntry, 0);
                                    if (skillId > 0 && level > 0) {
                                        bonus.skillLevels.put(skillId, level);
                                    }
                                }
                            }
                            bonuses.add(bonus);
                        }
                    }
                    if (!bonuses.isEmpty()) {
                        registerSet(setId, itemIds, bonuses.toArray(new SetBonus[0]));
                        System.out.println("[SetItemManager] Loaded set " + setId + " (" + setName + "), " + itemIds.length + " items, " + bonuses.size() + " tiers.");
                    } else {
                        System.err.println("[SetItemManager] Set " + setId + " has no Effect data, skipping.");
                    }
                } catch (Exception e) {
                    System.err.println("[SetItemManager] Error loading set entry: " + e.getMessage());
                    e.printStackTrace();
                }
            }
        } catch (Exception e) {
            System.err.println("[SetItemManager] Failed to load SetItemInfo.img: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * 从 DB 配置表加载套装加成（DB 为最终来源，覆盖 WZ 同名套装）。
     * 仅当 set_id 存在于 WZ 花名册（validWzSetIds）时才注册，否则跳过并记录告警。
     */
    private static void loadFromDb() {
        try {
            SetItemMapper mapper = ServerManager.getApplicationContext().getBean(SetItemMapper.class);
            List<SetItemDO> list = mapper.selectAll();
            for (SetItemDO row : list) {
                if (row.getEnabled() == null || row.getEnabled() != 1) {
                    continue;
                }
                int setId = row.getSetId();
                if (!validWzSetIds.contains(setId)) {
                    lastReloadWarnings.add("套装 " + setId + " (" + row.getSetName() + ") 在 WZ 花名册中不存在，已跳过（需先在 WZ 中配置该 set_id 或点“一键写入服务端WZ”）");
                    continue;
                }
                List<SetItemTierDTO> tiers = JSON.parseArray(row.getTiersJson(), SetItemTierDTO.class);
                if (tiers == null || tiers.isEmpty()) {
                    lastReloadWarnings.add("套装 " + setId + " (" + row.getSetName() + ") 没有档位配置，已跳过");
                    continue;
                }
                Map<Integer, SetBonus> bonusMap = new HashMap<>();
                for (SetItemTierDTO t : tiers) {
                    if (t.getRequiredCount() == null) {
                        continue;
                    }
                    SetBonus b = new SetBonus(t.getRequiredCount());
                    b.str = nvl(t.getStr());
                    b.dex = nvl(t.getDex());
                    b.int_ = nvl(t.getInt_());
                    b.luk = nvl(t.getLuk());
                    b.pad = nvl(t.getPad());
                    b.mad = nvl(t.getMad());
                    b.pdd = nvl(t.getPdd());
                    b.mdd = nvl(t.getMdd());
                    b.acc = nvl(t.getAcc());
                    b.eva = nvl(t.getEva());
                    b.speed = nvl(t.getSpeed());
                    b.jump = nvl(t.getJump());
                    b.maxHp = nvl(t.getMaxHp());
                    b.maxMp = nvl(t.getMaxMp());
                    b.finalDamagePercent = nvl(t.getFinalDamagePercent());
                    b.damageSkinId = nvl(t.getDamageSkinId());
                    if (t.getSkills() != null) {
                        for (SetItemSkillDTO s : t.getSkills()) {
                            if (s.getSkillId() != null && s.getSkillId() > 0 && s.getLevel() != null && s.getLevel() > 0) {
                                b.skillLevels.put(s.getSkillId(), s.getLevel());
                            }
                        }
                    }
                    bonusMap.put(t.getRequiredCount(), b);
                }
                setBonuses.put(setId, bonusMap);
                // DB 的部件列表作为该套装的权威来源，补充到 itemToSet
                if (row.getItemIds() != null && !row.getItemIds().isBlank()) {
                    for (String s : row.getItemIds().split(",")) {
                        s = s.trim();
                        if (!s.isEmpty()) {
                            itemToSet.put(Integer.parseInt(s), setId);
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[SetItemManager] Failed to load set_item from DB: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static int nvl(Integer v) {
        return v == null ? 0 : v;
    }

    /**
     * 重新加载：清空并依次重建 WZ 花名册 + DB 加成。供 GMS-UI “应用并热重载” 调用。
     */
    public static synchronized void reload() {
        itemToSet.clear();
        setBonuses.clear();
        validWzSetIds = new HashSet<>();
        lastReloadWarnings = new ArrayList<>();
        loadFromWz();
        loadFromDb();
        refreshOnlinePlayers();
    }

    /**
     * reload 后通知所有在线角色重新计算并下发套装加成（最终伤害/技能/展示封包）。
     * 上下文未就绪（如静态初始化阶段）时跳过，不影响配置生效（下次登录/换装会重算）。
     */
    private static void refreshOnlinePlayers() {
        try {
            Server server = Server.getInstance();
            if (server == null) {
                return;
            }
            for (World world : server.getWorlds()) {
                for (Character chr : world.getPlayerStorage().getAllCharacters()) {
                    chr.resetSetSkillBonusCache();   // 允许重发全量 0x176，使配置改动免重登生效
                    chr.refreshSetBonus();
                }
            }
        } catch (Throwable t) {
            System.err.println("[SetItemManager] refresh online players after reload failed: " + t.getMessage());
        }
    }

    public static Set<Integer> getValidWzSetIds() {
        return Collections.unmodifiableSet(validWzSetIds);
    }

    /**
     * 所有「启用」套装 id（setBonuses 的 key）。
     * 仅当 set_id 存在于 WZ 花名册且 DB 启用时才会进入 setBonuses，
     * 因此可作为客户端门控「禁用不绘制」的权威启用集合（配合 Etc.wz XML 同步）。
     */
    public static Set<Integer> getEnabledSetIds() {
        return new HashSet<>(setBonuses.keySet());
    }

    public static boolean isSetValidInWz(int setId) {
        return validWzSetIds.contains(setId);
    }

    public static List<String> getLastReloadWarnings() {
        return new ArrayList<>(lastReloadWarnings);
    }

    private static void registerSet(int setId, int[] itemIds, SetBonus... bonuses) {
        for (int id : itemIds) itemToSet.put(id, setId);
        Map<Integer, SetBonus> map = new HashMap<>();
        for (SetBonus b : bonuses) map.put(b.requiredCount, b);
        setBonuses.put(setId, map);
    }

    public static int getSetId(int itemId) {
        return itemToSet.getOrDefault(itemId, 0);
    }

    public static SetBonus getBonus(int setId, int equipCount) {
        Map<Integer, SetBonus> map = setBonuses.get(setId);
        if (map == null) return null;
        int best = 0;
        SetBonus bestBonus = null;
        for (Map.Entry<Integer, SetBonus> e : map.entrySet()) {
            int need = e.getKey();
            if (need <= equipCount && need > best) {
                best = need;
                bestBonus = e.getValue();
            }
        }
        return bestBonus;
    }

    // ========== 公共方法 ==========

    /**
     * 获取角色当前所有套装的总加成
     */
    public static SetBonus getTotalSetBonus(Character chr) {
        SetBonus total = new SetBonus();
        Map<Integer, Integer> countMap = new HashMap<>();
        for (Item item : chr.getInventory(InventoryType.EQUIPPED).list()) {
            int setId = getSetId(item.getItemId());
            if (setId != 0) {
                countMap.put(setId, countMap.getOrDefault(setId, 0) + 1);
            }
        }
        if (!countMap.isEmpty()) {
            System.out.println("[SetItemDiag] getTotalSetBonus char=" + chr.getName() + " setIds=" + countMap);
        }
        int maxSkin = 0;
        for (Map.Entry<Integer, Integer> entry : countMap.entrySet()) {
            SetBonus bonus = getBonus(entry.getKey(), entry.getValue());
            if (bonus != null) {
                total.str += bonus.str;
                total.dex += bonus.dex;
                total.int_ += bonus.int_;
                total.luk += bonus.luk;
                total.pad += bonus.pad;
                total.mad += bonus.mad;
                total.pdd += bonus.pdd;
                total.mdd += bonus.mdd;
                total.acc += bonus.acc;
                total.eva += bonus.eva;
                total.speed += bonus.speed;
                total.jump += bonus.jump;
                total.maxHp += bonus.maxHp;
                total.maxMp += bonus.maxMp;
                total.finalDamagePercent += bonus.finalDamagePercent;
                if (bonus.damageSkinId > maxSkin) {
                    maxSkin = bonus.damageSkinId;
                }
                for (Map.Entry<Integer, Integer> e : bonus.skillLevels.entrySet()) {
                    int originalSkillId = e.getKey();
                    int addLevel = e.getValue();
                    int newSkillId = convertSkillIdByJob(originalSkillId, chr.getJob().getId());
                    if (newSkillId != -1) {
                        total.skillLevels.merge(newSkillId, addLevel, Integer::sum);
                    } else {
                        total.skillLevels.merge(originalSkillId, addLevel, Integer::sum);
                    }
                }
            }
        }
        total.damageSkinId = maxSkin;
        return total;
    }

    /**
     * 获取角色已装备的各套装件数，Map<setId, 已装备件数>。
     * 用于「查看他人装备」时把被查看玩家的真实套装件数下发给查看者客户端。
     */
    public static Map<Integer, Integer> getEquippedSetCounts(Character chr) {
        Map<Integer, Integer> countMap = new HashMap<>();
        if (chr == null) {
            return countMap;
        }
        for (Item item : chr.getInventory(InventoryType.EQUIPPED).list()) {
            if (item == null) {
                continue;
            }
            int setId = getSetId(item.getItemId());
            if (setId != 0) {
                countMap.put(setId, countMap.getOrDefault(setId, 0) + 1);
            }
        }
        return countMap;
    }

    // 技能名缓存（WZ String/Skill.img 读取较贵，按 id 缓存；只读，无需强一致）
    private static final Map<Integer, String> skillNameCache = new java.util.concurrent.ConcurrentHashMap<>();

    private static String getSkillName(int skillId) {
        String cached = skillNameCache.get(skillId);
        if (cached != null) return cached;
        String name = "";
        try {
            Data skillRoot = DataProviderFactory.getDataProvider(WZFiles.STRING).getData("Skill.img");
            if (skillRoot != null) {
                Data node = skillRoot.getChildByPath(String.valueOf(skillId));
                if (node != null) {
                    name = DataTool.getString("name", node, "");
                }
            }
        } catch (Exception e) {
            // 读取失败则用兜底名
        }
        if (name == null || name.isEmpty()) name = "技能 " + skillId;
        skillNameCache.put(skillId, name);
        return name;
    }

    /**
     * 获取角色当前每个已激活套装的「技能加成文本」，按 setId 分组。
     * 文本由服务端拼好（技能名 + 加成等级，含职业转换），直接下发，
     * 客户端在套装面板读取 incSkillLevel 为空时替换为该文本显示。
     * @return Map<setId, 技能加成文本>
     */
    /**
     * 获取角色当前「拥有」的套装（背包或已装备，至少1件）的技能加成预览文本，按 setId 分组。
     * 与 getTotalSetBonus 不同：本方法面向「展示/预览」，不要求套装已激活，
     * 因此即使未穿满也会下发技能文字（客户端在套装面板/背包悬停时以未激活灰色显示）。
     * 实际技能等级仍由 getTotalSetBonus 按激活档位下发，WZ 不参与生效。
     * @return Map<setId, 技能加成文本>
     */
    public static Map<Integer, String> getSetSkillBonusText(Character chr) {
        Set<Integer> ownedSets = new LinkedHashSet<>();
        for (Item item : chr.getInventory(InventoryType.EQUIPPED).list()) {
            int setId = getSetId(item.getItemId());
            if (setId != 0) ownedSets.add(setId);
        }
        for (Item item : chr.getInventory(InventoryType.EQUIP).list()) {
            int setId = getSetId(item.getItemId());
            if (setId != 0) ownedSets.add(setId);
        }
        int job = chr.getJob().getId();
        Map<Integer, String> result = new LinkedHashMap<>();
        for (int setId : ownedSets) {
            String text = buildSetSkillText(setId, job);
            if (!text.isEmpty()) result.put(setId, text);
        }
        return result;
    }

    /**
     * 取某套装「含技能加成的最高档位」拼成文字（职业转换后）。
     * 用于预览：即使该档位未激活，也展示套装会加什么技能。
     */
    public static String buildSetSkillText(int setId, int job) {
        Map<Integer, SetBonus> map = setBonuses.get(setId);
        if (map == null || map.isEmpty()) return "";
        SetBonus best = null;
        for (SetBonus b : map.values()) {
            if (b.skillLevels != null && !b.skillLevels.isEmpty()) {
                if (best == null || b.requiredCount > best.requiredCount) best = b;
            }
        }
        if (best == null) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, Integer> sk : best.skillLevels.entrySet()) {
            int converted = convertSkillIdByJob(sk.getKey(), job);
            int id = converted != -1 ? converted : sk.getKey();
            if (sb.length() > 0) sb.append(", ");
            sb.append(getSkillName(id)).append(" : +").append(sk.getValue()).append("级");
        }
        return sb.toString();
    }

    /**
     * 取「全部含技能加成档位」的套装技能文案（按 setId 分组），一次性下发给客户端缓存。
     * 与 getSetSkillBonusText 不同：本方法不依赖角色是否拥有该套装，遍历 setBonuses 所有含 skillLevels 的 setId。
     * 客户端进入地图后接收并缓存，之后换装不再重发；WZ 仍只提供占位标志，文案以服务端为准。
     * @return Map<setId, 技能加成文本>
     */
    public static Map<Integer, String> getAllSetSkillBonusText(int job) {
        Map<Integer, String> result = new LinkedHashMap<>();
        for (int setId : setBonuses.keySet()) {
            String text = buildSetSkillText(setId, job);
            if (!text.isEmpty()) result.put(setId, text);
        }
        return result;
    }


    /**
     * 角色是否「拥有」任一含技能加成的套装（背包或已装备）。
     * 用于判断 EMPTY 日志是否值得告警（正常无技能套装则静默）。
     */
    public static boolean hasOwnedSetWithSkillLevels(Character chr) {
        Set<Integer> ownedSets = new LinkedHashSet<>();
        for (Item item : chr.getInventory(InventoryType.EQUIPPED).list()) {
            int setId = getSetId(item.getItemId());
            if (setId != 0) ownedSets.add(setId);
        }
        for (Item item : chr.getInventory(InventoryType.EQUIP).list()) {
            int setId = getSetId(item.getItemId());
            if (setId != 0) ownedSets.add(setId);
        }
        for (int setId : ownedSets) {
            Map<Integer, SetBonus> map = setBonuses.get(setId);
            if (map == null) continue;
            for (SetBonus b : map.values()) {
                if (b.skillLevels != null && !b.skillLevels.isEmpty()) return true;
            }
        }
        return false;
    }

    /**
     * 生成套装描述
     */
    public static String getSetBonusDescription(Character chr) {
        SetBonus bonus = getTotalSetBonus(chr);
        if (bonus == null) return "";
        StringBuilder sb = new StringBuilder();
        boolean has = false;
        if (bonus.str != 0) { sb.append("力量 +").append(bonus.str).append(" "); has = true; }
        if (bonus.dex != 0) { sb.append("敏捷 +").append(bonus.dex).append(" "); has = true; }
        if (bonus.int_ != 0) { sb.append("智力 +").append(bonus.int_).append(" "); has = true; }
        if (bonus.luk != 0) { sb.append("运气 +").append(bonus.luk).append(" "); has = true; }
        if (bonus.pad != 0) { sb.append("物理攻击 +").append(bonus.pad).append(" "); has = true; }
        if (bonus.mad != 0) { sb.append("魔法攻击 +").append(bonus.mad).append(" "); has = true; }
        if (bonus.finalDamagePercent != 0) { sb.append("最终伤害 +").append(bonus.finalDamagePercent).append("% "); has = true; }
        if (bonus.damageSkinId != 0) { sb.append("伤害皮肤 #").append(bonus.damageSkinId).append(" "); has = true; }
        if (!bonus.skillLevels.isEmpty()) {
            for (Map.Entry<Integer, Integer> entry : bonus.skillLevels.entrySet()) {
                sb.append("技能[").append(entry.getKey()).append("]等级 +").append(entry.getValue()).append(" ");
            }
            has = true;
        }
        return has ? sb.toString().trim() : "";
    }

    private static int convertSkillIdByJob(int originalSkillId, int jobId) {
        if (originalSkillId == 1000001) {
            switch (jobId) {
                case 100: return 1001005;
                case 200: return 2001005;
                case 300: return 3001005;
                case 400: return 4000000;
                case 500: return 5000000;
                default: return -1;
            }
        }
        if (originalSkillId == 1000002) {
            switch (jobId) {
                case 110: case 120: case 130: return 1001005;
                case 210: return 2101004;
                case 220: return 2201005;
                case 230: return 2301004;
                case 310: return 3101005;
                case 320: return 3201005;
                case 410: return 4100001;
                case 420: return 4201005;
                case 510: return 5101003;
                case 520: return 5201001;
                default: return -1;
            }
        }
        if (originalSkillId == 1000003) {
            switch (jobId) {
                case 111: return 1111002;
                case 121: return 1211002;
                case 131: return 1311001;
                case 211: return 2111003;
                case 221: return 2211003;
                case 231: return 2301004;
                case 311: return 3111004;
                case 321: return 3211004;
                case 411: return 4111002;
                case 421: return 4211004;
                case 511: return 5111006;
                case 521: return 5211004;
                default: return -1;
            }
        }
        if (originalSkillId == 1000004) {
            switch (jobId) {
                case 112: return 1121008;
                case 122: return 1221009;
                case 132: return 1311001;
                case 212: return 2121006;
                case 222: return 2221006;
                case 232: return 2321000;
                case 312: return 3121004;
                case 322: return 3221001;
                case 412: return 4121007;
                case 422: return 4221007;
                case 512: return 5121007;
                case 522: return 5221004;
                default: return -1;
            }
        }
        return originalSkillId;
    }

    public static void applySetBonusToCharacter(Character chr, boolean sendPacket) {
        SetBonus bonus = getTotalSetBonus(chr);
        // 只更新最终伤害
        int newSetFinal = bonus.finalDamagePercent;
        if (chr.getSetFinalDamage() != newSetFinal) {
            chr.addSetFinalDamage(newSetFinal - chr.getSetFinalDamage());
        }
    }

    // ========== 内部类 SetBonus ==========
    public static class SetBonus {
        public int requiredCount;
        public int str, dex, int_, luk;
        public int pad, mad;
        public int pdd, mdd;
        public int acc, eva;
        public int speed, jump;
        public int maxHp, maxMp;
        public int finalDamagePercent;
        public int damageSkinId;
        public Map<Integer, Integer> skillLevels = new HashMap<>();

        public SetBonus(int requiredCount) { this.requiredCount = requiredCount; }
        public SetBonus() { this.requiredCount = 0; }

        public SetBonus str(int v) { this.str = v; return this; }
        public SetBonus dex(int v) { this.dex = v; return this; }
        public SetBonus int_(int v) { this.int_ = v; return this; }
        public SetBonus luk(int v) { this.luk = v; return this; }
        public SetBonus pad(int v) { this.pad = v; return this; }
        public SetBonus mad(int v) { this.mad = v; return this; }
        public SetBonus finalDamage(int v) { this.finalDamagePercent = v; return this; }
        public SetBonus damageSkin(int v) { this.damageSkinId = v; return this; }
        public SetBonus skillLevel(int skillId, int addLevel) {
            skillLevels.put(skillId, addLevel);
            return this;
        }
    }
}
