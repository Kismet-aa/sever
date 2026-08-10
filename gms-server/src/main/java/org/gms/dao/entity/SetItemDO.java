package org.gms.dao.entity;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 套装配置表（DB 为最终加成来源，WZ 仅作为套装花名册/存在性校验）。
 *
 * @author gms
 * @since 2026-07-09
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("set_item")
public class SetItemDO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 自增id
     */
    @Id(keyType = KeyType.Auto)
    private Long id;

    /**
     * 套装ID（对应 WZ SetItemInfo 的 set 节点，客户端套装窗 & 关联用）
     */
    private Integer setId;

    /**
     * 套装名（setItemName）
     */
    private String setName;

    /**
     * 套装完整件数
     */
    private Integer completeCount;

    /**
     * 部件 itemId 列表，逗号分隔
     */
    private String itemIds;

    /**
     * 是否启用：0=禁用 1=启用
     */
    private Integer enabled;

    /**
     * 排序
     */
    private Integer sortOrder;

    /**
     * 备注
     */
    private String remark;

    /**
     * 各档位配置（JSON 数组，元素为 SetItemTierDTO）
     */
    private String tiersJson;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;
}
