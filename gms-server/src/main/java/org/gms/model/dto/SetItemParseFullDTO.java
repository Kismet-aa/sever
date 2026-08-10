package org.gms.model.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * XML 解析为完整结构（用于前端“粘贴 XML 预览填充”对话框表单与档位）。
 */
@Data
public class SetItemParseFullDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer setId;
    private String setName;
    private Integer completeCount;
    private List<Integer> itemIds;
    private List<SetItemTierDTO> tiers;

    private boolean existsInDb;
    private boolean existsInWz;
}
