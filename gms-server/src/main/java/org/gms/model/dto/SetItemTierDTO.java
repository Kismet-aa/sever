package org.gms.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 套装单个件数档位（用于 tiers_json 序列化与 WZ 导入导出）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SetItemTierDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 需要的件数
     */
    private Integer requiredCount;

    private Integer str;
    private Integer dex;
    private Integer int_;
    private Integer luk;
    private Integer pad;
    private Integer mad;
    private Integer pdd;
    private Integer mdd;
    private Integer acc;
    private Integer eva;
    private Integer speed;
    private Integer jump;
    private Integer maxHp;
    private Integer maxMp;

    /**
     * 最终伤害%（incDamage）
     */
    private Integer finalDamagePercent;

    /**
     * 该档对应的伤害皮肤 id（仅 finalDamagePercent>0 时有意义）
     */
    private Integer damageSkinId;

    /**
     * 该档技能加成列表
     */
    private List<SetItemSkillDTO> skills;
}
