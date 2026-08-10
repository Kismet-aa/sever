package org.gms.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 导入 XML 后的预览项：供前端确认前展示套装名称与各档加成概览。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SetItemImportPreviewDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer setId;
    private String setName;
    private Integer completeCount;
    private String itemIds;
    private Integer tierCount;
    private Integer maxFinalDamagePercent;
    private Integer damageSkinId;

    /**
     * 是否已存在于 DB 配置表（存在则需用户决定是否覆盖）
     */
    private boolean existsInDb;

    /**
     * 是否存在于 WZ 花名册（不存在则应用后也不会生效）
     */
    private boolean existsInWz;
}
