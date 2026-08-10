package org.gms.service;

import com.alibaba.fastjson2.JSON;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.AllArgsConstructor;
import static org.gms.dao.entity.table.SetItemDOTableDef.SET_ITEM_D_O;
import org.gms.dao.entity.SetItemDO;
import org.gms.dao.mapper.SetItemMapper;
import org.gms.exception.BizException;
import org.gms.manager.ServerManager;
import org.gms.client.Job;
import org.gms.model.dto.SetItemImportPreviewDTO;
import org.gms.model.dto.SetItemParseFullDTO;
import org.gms.model.dto.SetItemSkillDTO;
import org.gms.model.dto.SetItemTierDTO;
import org.gms.model.dto.WzTreeNodeDTO;
import org.gms.provider.Data;
import org.gms.provider.DataDirectoryEntry;
import org.gms.provider.DataFileEntry;
import org.gms.provider.DataProvider;
import org.gms.provider.DataProviderFactory;
import org.gms.provider.DataTool;
import org.gms.provider.wz.WZFiles;
import org.gms.server.SetItemManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.w3c.dom.*;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@AllArgsConstructor
public class SetItemService {

    private final SetItemMapper setItemMapper;

    // ========== 基础 CRUD ==========

    public List<SetItemDO> list() {
        List<SetItemDO> all = setItemMapper.selectAll();
        all.sort(Comparator.comparing(SetItemDO::getSortOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(SetItemDO::getSetId, Comparator.nullsLast(Comparator.naturalOrder())));
        return all;
    }

    public SetItemDO getById(Long id) {
        return setItemMapper.selectOneById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void save(SetItemDO data) {
        // 最大件数校验：每个档位的需要件数不得超过最大件数
        if (data.getCompleteCount() != null && data.getTiersJson() != null && !data.getTiersJson().isBlank()) {
            List<SetItemTierDTO> tiers = JSON.parseArray(data.getTiersJson(), SetItemTierDTO.class);
            if (tiers != null) {
                for (SetItemTierDTO t : tiers) {
                    if (t.getRequiredCount() != null && t.getRequiredCount() > data.getCompleteCount()) {
                        throw new BizException("档位需要件数 " + t.getRequiredCount()
                                + " 不能超过最大件数 " + data.getCompleteCount());
                    }
                }
            }
        }
        Date now = new Date();
        if (data.getId() == null) {
            data.setCreateTime(now);
            data.setUpdateTime(now);
            if (data.getEnabled() == null) {
                data.setEnabled(1);
            }
            setItemMapper.insert(data);
        } else {
            data.setUpdateTime(now);
            setItemMapper.update(data);
        }
        // 与服务端 WZ 同步：启用则写入节点、禁用则移除节点，使客户端本地生效状态与服务端一致
        syncWz(data);
        SetItemManager.reload();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SetItemDO existing = setItemMapper.selectOneById(id);
        setItemMapper.deleteById(id);
        if (existing != null) {
            removeFromWz(existing.getSetId());
        }
        SetItemManager.reload();
    }

    public List<String> reload() {
        SetItemManager.reload();
        return SetItemManager.getLastReloadWarnings();
    }

    // ========== XML 完整解析（用于前端粘贴 XML 预览填充） ==========

    /**
     * 解析 XML 为完整结构（含每个档位的全部字段），供前端“新增套装”对话框预览并填充表单。
     */
    public List<SetItemParseFullDTO> parseXmlToStructure(String xml) {
        List<ParsedSet> parsed = parseSetItemXml(xml);
        List<SetItemParseFullDTO> result = new ArrayList<>();
        for (ParsedSet ps : parsed) {
            SetItemParseFullDTO dto = new SetItemParseFullDTO();
            dto.setSetId(ps.id);
            dto.setSetName(ps.name);
            dto.setCompleteCount(ps.completeCount);
            dto.setItemIds(ps.itemIds);
            dto.setTiers(ps.tiers);
            dto.setExistsInDb(findBySetId(ps.id) != null);
            dto.setExistsInWz(SetItemManager.isSetValidInWz(ps.id));
            result.add(dto);
        }
        return result;
    }

    // ========== WZ 目录树（前端多级级联多选数据源） ==========

    private static volatile List<WzTreeNodeDTO> cachedItemTree;
    private static volatile List<WzTreeNodeDTO> cachedSkillTree;

    private static final Map<String, String> PART_LABELS = new LinkedHashMap<>();
    static {
        PART_LABELS.put("Weapon", "武器");
        PART_LABELS.put("Cap", "头盔");
        PART_LABELS.put("Face", "脸饰");
        PART_LABELS.put("Eye", "眼饰");
        PART_LABELS.put("Earrings", "耳环");
        PART_LABELS.put("Coat", "上衣");
        PART_LABELS.put("Longcoat", "套装(全身)");
        PART_LABELS.put("Pants", "下衣");
        PART_LABELS.put("Shoes", "鞋");
        PART_LABELS.put("Glove", "手套");
        PART_LABELS.put("Shield", "盾牌");
        PART_LABELS.put("Cape", "披风");
        PART_LABELS.put("Ring", "戒指");
        PART_LABELS.put("Pendant", "吊坠");
        PART_LABELS.put("Belt", "腰带");
        PART_LABELS.put("Shoulder", "肩章");
        PART_LABELS.put("Medal", "勋章");
        PART_LABELS.put("Totem", "图腾");
        PART_LABELS.put("Android", "安卓");
        PART_LABELS.put("Mechanic", "机甲");
        PART_LABELS.put("Bit", "宠物装备");
        PART_LABELS.put("TamingMob", "骑兽");
        PART_LABELS.put("PetEquip", "宠物装备");
        PART_LABELS.put("Dragon", "龙");
        PART_LABELS.put("Pants2", "下衣2");
    }

    /**
     * 构建装备目录树：部位（Character.wz 顶层目录）→ 具体装备（叶子，值为 itemId）。
     * 名称取自 String.wz/Item.img。结果缓存。
     */
    public List<WzTreeNodeDTO> buildItemTree() {
        if (cachedItemTree != null) {
            return cachedItemTree;
        }
        List<WzTreeNodeDTO> result = new ArrayList<>();
        try {
            DataProvider charProvider = DataProviderFactory.getDataProvider(WZFiles.CHARACTER);
            Data itemStrRoot = DataProviderFactory.getDataProvider(WZFiles.STRING).getData("Item.img");
            for (DataFileEntry part : charProvider.getRoot().getFiles()) {
                Data partData = charProvider.getData(part.getName());
                if (partData == null) {
                    continue;
                }
                WzTreeNodeDTO partNode = new WzTreeNodeDTO();
                partNode.setLabel(PART_LABELS.getOrDefault(part.getName(), part.getName()));
                partNode.setValue("part:" + part.getName());
                partNode.setLeaf(false);
                List<WzTreeNodeDTO> items = new ArrayList<>();
                for (Data item : partData.getChildren()) {
                    int id;
                    try {
                        // 装备节点名形如 "0100xxxx.img"，需剥离 .img 后缀再解析（与 buildSkillTree 一致）
                        id = Integer.parseInt(item.getName().replace(".img", ""));
                    } catch (Exception e) {
                        continue;
                    }
                    WzTreeNodeDTO leaf = new WzTreeNodeDTO();
                    leaf.setValue(String.valueOf(id));
                    leaf.setLeaf(true);
                    String name = "";
                    if (itemStrRoot != null) {
                        Data itemNode = itemStrRoot.getChildByPath(String.valueOf(id));
                        if (itemNode != null) {
                            name = DataTool.getString("name", itemNode, "");
                        }
                    }
                    leaf.setLabel((name == null || name.isEmpty() ? String.valueOf(id) : name) + " (" + id + ")");
                    items.add(leaf);
                }
                if (!items.isEmpty()) {
                    items.sort(Comparator.comparing(WzTreeNodeDTO::getValue));
                    partNode.setChildren(items);
                    result.add(partNode);
                }
            }
            result.sort(Comparator.comparing(WzTreeNodeDTO::getValue));
        } catch (Exception e) {
            System.err.println("[SetItemService] build item tree failed: " + e.getMessage());
        }
        cachedItemTree = result;
        return result;
    }

    /**
     * 构建技能目录树：职业 → 2转职业 → 3转职业 → 4转职业 → 具体技能（叶子，值为 skillId）。
     * 例：战士 → 枪战士 → 龙骑士 → 黑骑士 → 技能。
     * 职业链由 skillId/10000 推导；节点名取自 Job 枚举，技能名取自 String.wz/Skill.img。结果缓存。
     */
    public List<WzTreeNodeDTO> buildSkillTree() {
        if (cachedSkillTree != null) {
            return cachedSkillTree;
        }
        Map<Integer, WzTreeNodeDTO> jobNodes = new LinkedHashMap<>();
        try {
            DataProvider skillProvider = DataProviderFactory.getDataProvider(WZFiles.SKILL);
            Data skillStrRoot = DataProviderFactory.getDataProvider(WZFiles.STRING).getData("Skill.img");
            DataDirectoryEntry root = skillProvider.getRoot();
            if (root != null) {
                for (DataFileEntry topDir : root.getFiles()) {
                    Data jobData;
                    try {
                        jobData = skillProvider.getData(topDir.getName());
                    } catch (Exception e) {
                        continue;
                    }
                    if (jobData == null) {
                        continue;
                    }
                    for (Data skillParent : jobData.getChildren()) {
                        if (!"skill".equals(skillParent.getName())) {
                            continue;
                        }
                        for (Data sk : skillParent.getChildren()) {
                            int skillId;
                            try {
                                skillId = Integer.parseInt(sk.getName());
                            } catch (Exception e) {
                                continue;
                            }
                        // 仅保留 5 大职业（战士/法师/弓箭手/飞侠/海盗）及其分支；
                        // 排除新手(0)、GM(800/900/910)、骑士团(1000+)；
                        // 注意：v83 职业技能 id 为 7 位数（如 1001001/1121006），不能一刀切排除 >=1000000；
                        // 仅排除 0x176 套装通用技能（1000001~1000004，按职业转换，不归属任何职业树）。
                        if (skillId >= 1000001 && skillId <= 1000004) {
                            continue;
                        }
                            int jobId = skillId / 10000;
                            int baseJobId = (jobId / 100) * 100;
                            if (baseJobId != 100 && baseJobId != 200 && baseJobId != 300
                                    && baseJobId != 400 && baseJobId != 500) {
                                continue;
                            }
                            // 职业链：职业 → 2转职业 → 3转职业 → 4转职业
                            // 例：战士 → 枪战士 → 龙骑士 → 黑骑士
                            List<Integer> chain = jobChain(jobId);
                            if (chain == null) {
                                continue;
                            }
                            String name = "";
                            if (skillStrRoot != null) {
                                Data skNode = skillStrRoot.getChildByPath(String.valueOf(skillId));
                                if (skNode != null) {
                                    name = DataTool.getString("name", skNode, "");
                                }
                            }
                            if (name == null || name.isEmpty()) {
                                name = "技能 " + skillId;
                            }
                            String advLabel = skillAdvanceLabel(skillId, Job.getById(baseJobId).getName());
                            WzTreeNodeDTO leaf = new WzTreeNodeDTO();
                            leaf.setValue(String.valueOf(skillId));
                            leaf.setLeaf(true);
                            leaf.setLabel(advLabel + "·" + name + " (" + skillId + ")");
                            // 在职业链上逐级建立/挂载节点
                            WzTreeNodeDTO parentNode = null;
                            for (int j = 0; j < chain.size(); j++) {
                                int jid = chain.get(j);
                                WzTreeNodeDTO node = jobNodes.computeIfAbsent(jid, k -> makeJobNode(k));
                                if (parentNode != null && !nodeHasChild(parentNode, node)) {
                                    parentNode.getChildren().add(node);
                                }
                                parentNode = node;
                            }
                            // 叶子（技能）挂到最深的职业节点下
                            if (parentNode != null && !nodeHasChild(parentNode, leaf)) {
                                parentNode.getChildren().add(leaf);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[SetItemService] build skill tree failed: " + e.getMessage());
        }
        // 仅保留 5 大职业作为顶层节点，保持职业顺序
        List<WzTreeNodeDTO> result = new ArrayList<>();
        for (int base : new int[]{100, 200, 300, 400, 500}) {
            WzTreeNodeDTO n = jobNodes.get(base);
            if (n != null) {
                sortJobTree(n);
                result.add(n);
            }
        }
        cachedSkillTree = result;
        return result;
    }

    private static String skillJobLabel(int skillId) {
        // 套装通用技能（0x176 按职业转换），单独归类
        if (skillId >= 1000001 && skillId <= 1000004) {
            return "通用(0x176按职业)";
        }
        int jobId = skillId / 10000;
        if (jobId == 0) {
            return "新手";
        }
        int baseJobId = (jobId / 100) * 100;
        Job base = Job.getById(baseJobId);
        return base != null ? base.getName() : ("职业" + baseJobId);
    }

    private static String skillAdvanceLabel(int skillId, String jobLabel) {
        if (jobLabel.startsWith("通用")) {
            return "按职业转换";
        }
        int jobId = skillId / 10000;
        int lastTwo = jobId % 100;
        return switch (lastTwo) {
            case 0 -> "1转";
            case 10, 20, 30 -> "2转";
            case 11, 21, 31 -> "3转";
            case 12, 22, 32 -> "4转";
            default -> "其他";
        };
    }

    /**
     * 由 jobId 推导职业链（从基础职业到该技能所属职业的逐级路径）。
     * 例：111(龙骑士) -> [100(战士), 110(枪战士), 111(龙骑士)]
     *     112(黑骑士) -> [100, 110, 111, 112]
     *     110(枪战士) -> [100, 110]
     *     100(剑士/1转) -> [100]
     * 返回 null 表示非法职业（如不存在的转职），调用方应跳过该技能。
     */
    private static List<Integer> jobChain(int jobId) {
        int base = (jobId / 100) * 100;
        int lastTwo = jobId % 100;
        List<Integer> chain = new ArrayList<>();
        if (lastTwo == 0) {
            // 1转（剑士等）：直接挂在职业节点下
            chain.add(base);
        } else if (lastTwo % 10 == 0) {
            // 2转：110 / 120 / 130
            chain.add(base);
            chain.add(jobId);
        } else if (lastTwo % 10 == 1) {
            // 3转：111 / 121 / 131
            chain.add(base);
            chain.add(jobId - 1);
            chain.add(jobId);
        } else if (lastTwo % 10 == 2) {
            // 4转：112 / 122 / 132
            chain.add(base);
            chain.add(jobId - 2);
            chain.add(jobId - 1);
            chain.add(jobId);
        } else {
            return null;
        }
        return chain;
    }

    private static WzTreeNodeDTO makeJobNode(int jobId) {
        WzTreeNodeDTO n = new WzTreeNodeDTO();
        Job j = Job.getById(jobId);
        n.setLabel(j != null ? j.getName() : ("职业" + jobId));
        n.setValue("job:" + jobId);
        n.setLeaf(false);
        n.setChildren(new ArrayList<>());
        return n;
    }

    private static boolean nodeHasChild(WzTreeNodeDTO parent, WzTreeNodeDTO child) {
        if (parent.getChildren() == null) {
            return false;
        }
        return parent.getChildren().stream()
                .anyMatch(c -> c.getValue() != null && c.getValue().equals(child.getValue()));
    }

    /** 递归排序：职业节点按 jobId 升序在前，技能叶子（数值键）排在后 */
    private static void sortJobTree(WzTreeNodeDTO node) {
        List<WzTreeNodeDTO> children = node.getChildren();
        if (children == null) {
            return;
        }
        children.sort((a, b) -> Integer.compare(nodeSortKey(a), nodeSortKey(b)));
        for (WzTreeNodeDTO c : children) {
            if (!c.isLeaf() && c.getChildren() != null) {
                sortJobTree(c);
            }
        }
    }

    private static int nodeSortKey(WzTreeNodeDTO n) {
        String v = n.getValue();
        if (v != null && v.startsWith("job:")) {
            try {
                return Integer.parseInt(v.substring(4));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        // 叶子（技能）：排在职业节点之后
        return 100000;
    }

    private SetItemDO findBySetId(int setId) {
        return setItemMapper.selectOneByQuery(QueryWrapper.create().where(SET_ITEM_D_O.SET_ID.eq(setId)));
    }

    // ========== 导入（AB 结合：已存在先提示，由用户决定是否覆盖） ==========

    /**
     * 解析 XML 并预览，不落库。返回每个套装的概览 + 是否已存在于 DB / WZ。
     */
    public List<SetItemImportPreviewDTO> importPreview(String xml) {
        List<ParsedSet> parsed = parseSetItemXml(xml);
        List<SetItemImportPreviewDTO> result = new ArrayList<>();
        for (ParsedSet ps : parsed) {
            int maxFinal = 0;
            int skin = 0;
            for (SetItemTierDTO t : ps.tiers) {
                if (t.getFinalDamagePercent() != null && t.getFinalDamagePercent() > maxFinal) {
                    maxFinal = t.getFinalDamagePercent();
                }
                if (t.getDamageSkinId() != null && t.getDamageSkinId() > skin) {
                    skin = t.getDamageSkinId();
                }
            }
            result.add(SetItemImportPreviewDTO.builder()
                    .setId(ps.id)
                    .setName(ps.name)
                    .completeCount(ps.completeCount)
                    .itemIds(String.join(",", ps.itemIds.stream().map(String::valueOf).toList()))
                    .tierCount(ps.tiers.size())
                    .maxFinalDamagePercent(maxFinal)
                    .damageSkinId(skin)
                    .existsInDb(findBySetId(ps.id) != null)
                    .existsInWz(SetItemManager.isSetValidInWz(ps.id))
                    .build());
        }
        return result;
    }

    /**
     * 确认导入并落库。若 overwrite=false 且存在同名 setId，则抛出冲突提示由前端询问覆盖。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<String> importConfirm(String xml, boolean overwrite) {
        List<ParsedSet> parsed = parseSetItemXml(xml);
        List<Integer> conflicts = new ArrayList<>();
        for (ParsedSet ps : parsed) {
            if (findBySetId(ps.id) != null && !overwrite) {
                conflicts.add(ps.id);
            }
        }
        if (!conflicts.isEmpty()) {
            throw new BizException("以下套装已存在于配置表，请确认是否覆盖：" + conflicts);
        }
        for (ParsedSet ps : parsed) {
            SetItemDO row = toDO(ps);
            SetItemDO existing = findBySetId(ps.id);
            if (existing != null) {
                row.setId(existing.getId());
                setItemMapper.update(row);
            } else {
                setItemMapper.insert(row);
            }
        }
        SetItemManager.reload();
        return SetItemManager.getLastReloadWarnings();
    }

    // ========== 导出 XML ==========

    public String exportXml(Integer setId) {
        SetItemDO row = findBySetId(setId);
        if (row == null) {
            throw new BizException("套装 " + setId + " 不存在");
        }
        return buildFullXml(Collections.singletonList(row));
    }

    public String exportAllXml() {
        List<SetItemDO> rows = setItemMapper.selectAll();
        rows.removeIf(r -> r.getEnabled() == null || r.getEnabled() != 1);
        return buildFullXml(rows);
    }

    // ========== 一键写入服务端 WZ ==========

    /**
     * 将指定套装生成 SetItemInfo.img.xml 片段，合并写入服务端 Etc.wz/SetItemInfo.img.xml
     * （语言目录 wz-zh-CN/Etc.wz 优先，仅花名册/显示用）。
     */
    @Transactional(rollbackFor = Exception.class)
    public List<String> writeWz(Integer setId) {
        SetItemDO row = findBySetId(setId);
        if (row == null) {
            throw new BizException("套装 " + setId + " 不存在");
        }
        writeWzInternal(row);
        SetItemManager.reload();
        return SetItemManager.getLastReloadWarnings();
    }

    /**
     * 将套装节点合并写入服务端 Etc.wz/SetItemInfo.img.xml（启用/同步用）。
     * 已存在同名 setId 节点时先移除再追加，保证幂等。
     */
    private void writeWzInternal(SetItemDO row) {
        try {
            Path file = WZFiles.ETC.getFile().resolve("SetItemInfo.img.xml");
            Document doc;
            if (Files.exists(file)) {
                doc = parseDocument(file);
            } else {
                DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
                DocumentBuilder db = dbf.newDocumentBuilder();
                doc = db.newDocument();
                Element root = doc.createElement("imgdir");
                root.setAttribute("name", "SetItemInfo.img");
                doc.appendChild(root);
            }
            Element root = doc.getDocumentElement();
            // 移除已存在的同名 set 节点
            NodeList children = root.getChildNodes();
            List<Element> toRemove = new ArrayList<>();
            for (int i = 0; i < children.getLength(); i++) {
                Node n = children.item(i);
                if (n.getNodeType() == Node.ELEMENT_NODE && "imgdir".equals(n.getNodeName())
                        && String.valueOf(row.getSetId()).equals(((Element) n).getAttribute("name"))) {
                    toRemove.add((Element) n);
                }
            }
            toRemove.forEach(root::removeChild);

            root.appendChild(buildSetElement(doc, row));

            Path parent = file.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            writeDoc(doc, file);
        } catch (Exception e) {
            throw new BizException("写入 WZ 文件失败：" + e.getMessage());
        }
    }

    /**
     * 从服务端 Etc.wz/SetItemInfo.img.xml 移除指定 setId 节点（禁用/删除用）。
     * 节点不存在时直接返回，不报错。
     */
    private void removeFromWz(Integer setId) {
        if (setId == null) {
            return;
        }
        try {
            Path file = WZFiles.ETC.getFile().resolve("SetItemInfo.img.xml");
            if (!Files.exists(file)) {
                return;
            }
            Document doc = parseDocument(file);
            Element root = doc.getDocumentElement();
            NodeList children = root.getChildNodes();
            List<Element> toRemove = new ArrayList<>();
            for (int i = 0; i < children.getLength(); i++) {
                Node n = children.item(i);
                if (n.getNodeType() == Node.ELEMENT_NODE && "imgdir".equals(n.getNodeName())
                        && String.valueOf(setId).equals(((Element) n).getAttribute("name"))) {
                    toRemove.add((Element) n);
                }
            }
            if (toRemove.isEmpty()) {
                return;
            }
            toRemove.forEach(root::removeChild);
            writeDoc(doc, file);
        } catch (Exception e) {
            throw new BizException("移除 WZ 文件节点失败：" + e.getMessage());
        }
    }

    /**
     * 依据 DB 的 enabled 标记与服务端 WZ 同步：启用(enabled=1)写入节点，禁用(enabled!=1)移除节点，
     * 保证客户端本地是否生效与服务端配置一致。
     */
    private void syncWz(SetItemDO row) {
        if (row.getEnabled() != null && row.getEnabled() == 1) {
            writeWzInternal(row);
        } else {
            removeFromWz(row.getSetId());
        }
    }

    public Path getWzFilePath() {
        return WZFiles.ETC.getFile().resolve("SetItemInfo.img.xml");
    }

    // ========== 内部工具 ==========

    private static class ParsedSet {
        int id;
        String name = "";
        int completeCount = 0;
        List<Integer> itemIds = new ArrayList<>();
        List<SetItemTierDTO> tiers = new ArrayList<>();
    }

    private SetItemDO toDO(ParsedSet ps) {
        SetItemDO row = SetItemDO.builder()
                .setId(ps.id)
                .setName(ps.name)
                .completeCount(ps.completeCount)
                .itemIds(String.join(",", ps.itemIds.stream().map(String::valueOf).toList()))
                .enabled(1)
                .sortOrder(0)
                .tiersJson(JSON.toJSONString(ps.tiers))
                .build();
        Date now = new Date();
        row.setCreateTime(now);
        row.setUpdateTime(now);
        return row;
    }

    private List<ParsedSet> parseSetItemXml(String xml) {
        try {
            List<ParsedSet> result = new ArrayList<>();
            Document doc = parseDocumentFromString(xml);
            Element root = doc.getDocumentElement();
            NodeList setNodes = root.getChildNodes();
            for (int i = 0; i < setNodes.getLength(); i++) {
                Node setNode = setNodes.item(i);
                if (setNode.getNodeType() != Node.ELEMENT_NODE || !"imgdir".equals(setNode.getNodeName())) {
                    continue;
                }
                ParsedSet ps = new ParsedSet();
                ps.id = Integer.parseInt(attr(setNode, "name"));
                NodeList children = setNode.getChildNodes();
                for (int j = 0; j < children.getLength(); j++) {
                    Node c = children.item(j);
                    if (c.getNodeType() != Node.ELEMENT_NODE) {
                        continue;
                    }
                    String tag = c.getNodeName();
                    String cname = attr(c, "name");
                    if ("string".equals(tag) && "setItemName".equals(cname)) {
                        ps.name = attr(c, "value");
                    } else if ("short".equals(tag) && "completeCount".equals(cname)) {
                        ps.completeCount = parseIntSafe(attr(c, "value"));
                    } else if ("imgdir".equals(tag) && "ItemID".equals(cname)) {
                        NodeList items = c.getChildNodes();
                        for (int k = 0; k < items.getLength(); k++) {
                            Node it = items.item(k);
                            if (it.getNodeType() == Node.ELEMENT_NODE && "int".equals(it.getNodeName())) {
                                ps.itemIds.add(parseIntSafe(attr(it, "value")));
                            }
                        }
                    } else if ("imgdir".equals(tag) && "Effect".equals(cname)) {
                        NodeList tiers = c.getChildNodes();
                        for (int k = 0; k < tiers.getLength(); k++) {
                            Node tier = tiers.item(k);
                            if (tier.getNodeType() != Node.ELEMENT_NODE || !"imgdir".equals(tier.getNodeName())) {
                                continue;
                            }
                            SetItemTierDTO t = new SetItemTierDTO();
                            t.setRequiredCount(parseIntSafe(attr(tier, "name")));
                            NodeList tchildren = tier.getChildNodes();
                            for (int m = 0; m < tchildren.getLength(); m++) {
                                Node tc = tchildren.item(m);
                                if (tc.getNodeType() != Node.ELEMENT_NODE) {
                                    continue;
                                }
                                String tcname = attr(tc, "name");
                                int val = parseIntSafe(attr(tc, "value"));
                                switch (tcname) {
                                    case "incSTR": t.setStr(val); break;
                                    case "incDEX": t.setDex(val); break;
                                    case "incINT": t.setInt_(val); break;
                                    case "incLUK": t.setLuk(val); break;
                                    case "incPAD": t.setPad(val); break;
                                    case "incMAD": t.setMad(val); break;
                                    case "incPDD": t.setPdd(val); break;
                                    case "incMDD": t.setMdd(val); break;
                                    case "incACC": t.setAcc(val); break;
                                    case "incEVA": t.setEva(val); break;
                                    case "incSpeed": t.setSpeed(val); break;
                                    case "incJump": t.setJump(val); break;
                                    case "incMHP": t.setMaxHp(val); break;
                                    case "incMMP": t.setMaxMp(val); break;
                                    case "incDamage": t.setFinalDamagePercent(parseFinalDamagePercent(attr(tc, "value"))); break;
                                    case "damageSkin": t.setDamageSkinId(val); break;
                                    case "Skill":
                                        List<SetItemSkillDTO> skills = new ArrayList<>();
                                        NodeList skNodes = tc.getChildNodes();
                                        for (int s = 0; s < skNodes.getLength(); s++) {
                                            Node sk = skNodes.item(s);
                                            if (sk.getNodeType() == Node.ELEMENT_NODE && "imgdir".equals(sk.getNodeName())) {
                                                int sid = 0, slv = 0;
                                                NodeList skc = sk.getChildNodes();
                                                for (int s2 = 0; s2 < skc.getLength(); s2++) {
                                                    Node sc = skc.item(s2);
                                                    if (sc.getNodeType() == Node.ELEMENT_NODE) {
                                                        String scn = attr(sc, "name");
                                                        if ("id".equals(scn)) sid = parseIntSafe(attr(sc, "value"));
                                                        else if ("level".equals(scn)) slv = parseIntSafe(attr(sc, "value"));
                                                    }
                                                }
                                                if (sid > 0 && slv > 0) {
                                                    skills.add(new SetItemSkillDTO(sid, slv));
                                                }
                                            }
                                        }
                                        if (!skills.isEmpty()) {
                                            t.setSkills(skills);
                                        }
                                        break;
                                    default:
                                        break;
                                }
                            }
                            ps.tiers.add(t);
                        }
                    }
                }
                result.add(ps);
            }
            return result;
        } catch (Exception e) {
            throw new BizException("解析 XML 失败：" + e.getMessage());
        }
    }

    private String buildFullXml(List<SetItemDO> rows) {
        try {
            DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
            DocumentBuilder db = dbf.newDocumentBuilder();
            Document doc = db.newDocument();
            Element root = doc.createElement("imgdir");
            root.setAttribute("name", "SetItemInfo.img");
            doc.appendChild(root);
            for (SetItemDO row : rows) {
                root.appendChild(buildSetElement(doc, row));
            }
            return docToString(doc);
        } catch (Exception e) {
            throw new BizException("生成 XML 失败：" + e.getMessage());
        }
    }

    private Element buildSetElement(Document doc, SetItemDO row) {
        Element setEl = doc.createElement("imgdir");
        setEl.setAttribute("name", String.valueOf(row.getSetId()));
        addChild(setEl, "string", "setItemName", escapeAttr(row.getSetName()));
        addChild(setEl, "short", "completeCount", String.valueOf(nvl(row.getCompleteCount())));

        Element itemIdEl = doc.createElement("imgdir");
        itemIdEl.setAttribute("name", "ItemID");
        if (row.getItemIds() != null && !row.getItemIds().isBlank()) {
            String[] ids = row.getItemIds().split(",");
            for (int i = 0; i < ids.length; i++) {
                addChild(itemIdEl, "int", String.valueOf(i), ids[i].trim());
            }
        }
        setEl.appendChild(itemIdEl);

        Element effectEl = doc.createElement("imgdir");
        effectEl.setAttribute("name", "Effect");
        List<SetItemTierDTO> tiers = JSON.parseArray(row.getTiersJson(), SetItemTierDTO.class);
        if (tiers != null) {
            for (SetItemTierDTO t : tiers) {
                if (t.getRequiredCount() == null) {
                    continue;
                }
                Element tierEl = doc.createElement("imgdir");
                tierEl.setAttribute("name", String.valueOf(t.getRequiredCount()));
                addShortIfNotZero(tierEl, "incSTR", t.getStr());
                addShortIfNotZero(tierEl, "incDEX", t.getDex());
                addShortIfNotZero(tierEl, "incINT", t.getInt_());
                addShortIfNotZero(tierEl, "incLUK", t.getLuk());
                addShortIfNotZero(tierEl, "incPAD", t.getPad());
                addShortIfNotZero(tierEl, "incMAD", t.getMad());
                addShortIfNotZero(tierEl, "incPDD", t.getPdd());
                addShortIfNotZero(tierEl, "incMDD", t.getMdd());
                addShortIfNotZero(tierEl, "incACC", t.getAcc());
                addShortIfNotZero(tierEl, "incEVA", t.getEva());
                addShortIfNotZero(tierEl, "incSpeed", t.getSpeed());
                addShortIfNotZero(tierEl, "incJump", t.getJump());
                addShortIfNotZero(tierEl, "incMHP", t.getMaxHp());
                addShortIfNotZero(tierEl, "incMMP", t.getMaxMp());
                addShortIfNotZero(tierEl, "incDamage", t.getFinalDamagePercent());
                if (nvl(t.getDamageSkinId()) > 0) {
                    addChild(tierEl, "int", "damageSkin", String.valueOf(t.getDamageSkinId()));
                }
                if (t.getSkills() != null && !t.getSkills().isEmpty()) {
                    Element skillEl = doc.createElement("imgdir");
                    skillEl.setAttribute("name", "Skill");
                    int idx = 0;
                    for (SetItemSkillDTO s : t.getSkills()) {
                        Element sEl = doc.createElement("imgdir");
                        sEl.setAttribute("name", String.valueOf(idx++));
                        addChild(sEl, "int", "id", String.valueOf(s.getSkillId()));
                        addChild(sEl, "short", "level", String.valueOf(s.getLevel()));
                        skillEl.appendChild(sEl);
                    }
                    tierEl.appendChild(skillEl);
                    // 占位空串：仅用于客户端(kaentake)判定本档位有技能加成，
                    // 实际文字由 0x176(SET_ITEM_SKILL_BONUS) 动态下发填充。
                    addChild(tierEl, "string", "incSkillLevel", "");
                }
                effectEl.appendChild(tierEl);
            }
        }
        setEl.appendChild(effectEl);
        return setEl;
    }

    private Element addChild(Element parent, String tag, String name, String value) {
        Element e = parent.getOwnerDocument().createElement(tag);
        e.setAttribute("name", name);
        e.setAttribute("value", value);
        parent.appendChild(e);
        return e;
    }

    private void addShortIfNotZero(Element parent, String name, Integer value) {
        if (nvl(value) != 0) {
            addChild(parent, "short", name, String.valueOf(value));
        }
    }

    private static String attr(Node n, String name) {
        Node a = n.getAttributes().getNamedItem(name);
        return a == null ? null : a.getNodeValue();
    }

    private static int parseIntSafe(String s) {
        if (s == null || s.isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * 容错解析最终伤害百分比：与客户端一致，incDamage 节点只填数字即可。
     * 兼容纯数字（如 "5"）与带说明文字的格式（如 "最终伤害+5%"、"+5%"、"5%"、"最终伤害5"），
     * 自动提取其中的整数；无法解析时返回 0。
     */
    private static final Pattern FINAL_DAMAGE_NUM = Pattern.compile("[+-]?\\d+");

    private static int parseFinalDamagePercent(String value) {
        if (value == null || value.isBlank()) {
            return 0;
        }
        String trimmed = value.trim();
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException ignored) {
            // 非纯数字，尝试从说明文字中提取数字
        }
        Matcher m = FINAL_DAMAGE_NUM.matcher(trimmed);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group());
            } catch (NumberFormatException ignored) {
                // 忽略
            }
        }
        return 0;
    }

    private static int nvl(Integer v) {
        return v == null ? 0 : v;
    }

    private static String escapeAttr(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private Document parseDocument(Path file) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = dbf.newDocumentBuilder();
        try (InputStream is = Files.newInputStream(file)) {
            return db.parse(is);
        }
    }

    private Document parseDocumentFromString(String xml) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        DocumentBuilder db = dbf.newDocumentBuilder();
        return db.parse(new InputSource(new StringReader(xml)));
    }

    private void writeDoc(Document doc, Path file) throws Exception {
        TransformerFactory tf = TransformerFactory.newInstance();
        Transformer t = tf.newTransformer();
        t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        t.setOutputProperty(OutputKeys.INDENT, "yes");
        t.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
        try (OutputStream os = Files.newOutputStream(file)) {
            t.transform(new DOMSource(doc), new StreamResult(os));
        }
    }

    private String docToString(Document doc) throws Exception {
        TransformerFactory tf = TransformerFactory.newInstance();
        Transformer t = tf.newTransformer();
        t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        t.setOutputProperty(OutputKeys.INDENT, "yes");
        t.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
        StringWriter sw = new StringWriter();
        t.transform(new DOMSource(doc), new StreamResult(sw));
        return sw.toString();
    }
}
