package org.gms.model.dto;

import lombok.Data;

/**
 * 物品检索结果（含 ID、名称、分类、部位），用于签到奖励明细的自动补全与名称/图标展示。
 */
@Data
public class ItemSearchVO {
    /** 物品ID */
    private Integer id;
    /** 物品名称 */
    private String name;
    /** 分类中文：装备/消耗/设置/其他/现金 */
    private String category;
    /** 分类类型：1=装备 2=消耗 3=设置 4=其他 5=现金 */
    private Integer categoryType;
    /** 部位（装备子类，如 武器/帽子；非装备为 -） */
    private String part;
}
