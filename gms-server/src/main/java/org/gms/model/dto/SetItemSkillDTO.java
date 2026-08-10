package org.gms.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 套装档位下的技能加成（用于 tiers_json 序列化与 WZ 导入导出）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SetItemSkillDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 技能 ID
     */
    private Integer skillId;

    /**
     * 提升的等级 +N
     */
    private Integer level;
}
