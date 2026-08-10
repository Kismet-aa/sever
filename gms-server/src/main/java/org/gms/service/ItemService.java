package org.gms.service;


import lombok.extern.slf4j.Slf4j;
import org.gms.client.inventory.Equip;
import org.gms.client.inventory.InventoryType;
import org.gms.constants.inventory.ItemConstants;
import org.gms.exception.BizException;
import org.gms.model.dto.ItemSearchVO;
import org.gms.server.ItemInformationProvider;
import org.gms.util.I18nUtil;
import org.gms.util.Pair;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
@Slf4j
public class ItemService {
    private static final int DEFAULT_SEARCH_LIMIT = 50;

    /** 按物品ID字符串升序排列的缓存，用于数字关键词前缀检索（构建一次后复用）。 */
    private volatile List<Pair<Integer, String>> sortedByIdCache;

    /** 取得按 ID 字符串升序排列的全量物品列表（懒加载并缓存）。 */
    private List<Pair<Integer, String>> getSortedById() {
        List<Pair<Integer, String>> s = sortedByIdCache;
        if (s == null) {
            synchronized (this) {
                s = sortedByIdCache;
                if (s == null) {
                    s = new ArrayList<>(ItemInformationProvider.getInstance().getAllItems());
                    s.sort(Comparator.comparing(p -> String.valueOf(p.getLeft())));
                    sortedByIdCache = s;
                }
            }
        }
        return s;
    }

    public Equip getEquipmentInfoByItemId(Integer itemId) {
        ItemInformationProvider ii = ItemInformationProvider.getInstance();
        String itemName = ii.getName(itemId);
        if (itemName == null) {
            throw new BizException(I18nUtil.getExceptionMessage("EQUIP_NOT_FOUND"));
        }

        if (!ItemConstants.getInventoryType(itemId).equals(InventoryType.EQUIP)) {
            throw new BizException(I18nUtil.getExceptionMessage("ONLY_SUPPORT_GIVE_EQUIP"));
        }

        return (Equip) ItemInformationProvider.getInstance().getEquipById(itemId);
    }

    /** 按关键词（物品ID前缀或名称片段）检索物品，最多返回 limit 条。 */
    public List<ItemSearchVO> search(String keyword, Integer limit) {
        String key = (keyword == null ? "" : keyword.trim()).toLowerCase();
        int max = (limit == null || limit <= 0) ? DEFAULT_SEARCH_LIMIT : limit;
        if (key.isEmpty()) {
            return new ArrayList<>();
        }

        boolean numeric = key.chars().allMatch(Character::isDigit);
        List<ItemSearchVO> result = new ArrayList<>();

        if (numeric) {
            // 数字关键词按 ID 前缀匹配，借助按 ID 字符串升序的缓存做二分定位，避免全表扫描
            List<Pair<Integer, String>> sorted = getSortedById();
            int start = lowerBoundByPrefix(sorted, key);
            for (int i = start; i < sorted.size() && result.size() < max; i++) {
                String idStr = String.valueOf(sorted.get(i).getLeft());
                if (!idStr.startsWith(key)) {
                    break;
                }
                ItemSearchVO vo = toVO(sorted.get(i).getLeft());
                if (vo != null) {
                    result.add(vo);
                }
            }
        } else {
            // 名称片段匹配（仍扫描全量，但上限 max 即可提前结束）
            for (Pair<Integer, String> p : ItemInformationProvider.getInstance().getAllItems()) {
                if (result.size() >= max) {
                    break;
                }
                if (p.getRight() != null && p.getRight().toLowerCase().contains(key)) {
                    ItemSearchVO vo = toVO(p.getLeft());
                    if (vo != null) {
                        result.add(vo);
                    }
                }
            }
        }
        return result;
    }

    /** 在按 ID 字符串升序排列的列表中，找到第一个 ID 字符串 >= key 的下标（二分）。 */
    private int lowerBoundByPrefix(List<Pair<Integer, String>> sorted, String key) {
        int lo = 0, hi = sorted.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            String idStr = String.valueOf(sorted.get(mid).getLeft());
            if (idStr.compareTo(key) >= 0) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return lo;
    }

    /** 查询单个物品的信息（名称/分类/部位），不存在返回 null。 */
    public ItemSearchVO getItemInfo(Integer id) {
        if (id == null || id <= 0) {
            return null;
        }
        ItemInformationProvider ii = ItemInformationProvider.getInstance();
        if (ii.getName(id) == null) {
            return null;
        }
        return toVO(id);
    }

    private ItemSearchVO toVO(int id) {
        ItemInformationProvider ii = ItemInformationProvider.getInstance();
        ItemSearchVO vo = new ItemSearchVO();
        vo.setId(id);
        vo.setName(ii.getName(id));
        InventoryType it = ItemConstants.getInventoryType(id);
        vo.setCategoryType((int) it.getType());
        vo.setCategory(categoryName(it));
        vo.setPart(partName(id, it));
        return vo;
    }

    private String categoryName(InventoryType it) {
        return switch (it) {
            case EQUIP -> "装备";
            case USE -> "消耗";
            case SETUP -> "设置";
            case ETC -> "其他";
            case CASH -> "现金";
            default -> "-";
        };
    }

    private String partName(int id, InventoryType it) {
        if (!it.equals(InventoryType.EQUIP)) {
            return "-";
        }
        return equipPartName(ItemInformationProvider.getInstance().getItemSubCategory(id));
    }

    private String equipPartName(String sub) {
        if (sub == null) {
            return "-";
        }
        return switch (sub) {
            case "Weapon" -> "武器";
            case "Cap" -> "帽子";
            case "Longcoat" -> "长袍";
            case "Coat" -> "上衣";
            case "Pants" -> "裤子";
            case "Shoes" -> "鞋子";
            case "Glove" -> "手套";
            case "Cape" -> "披风";
            case "Shield" -> "盾牌";
            case "Earrings" -> "耳环";
            case "Face" -> "脸饰";
            case "Eye" -> "眼饰";
            case "Ring" -> "戒指";
            case "Pendant" -> "项链";
            case "Belt" -> "腰带";
            case "Shoulder" -> "肩饰";
            case "Medal" -> "勋章";
            default -> sub;
        };
    }
}
