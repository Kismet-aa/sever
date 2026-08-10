package org.gms.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * WZ 目录树节点（用于前端多级级联多选：装备按部位、技能按职业→转）。
 */
@Data
public class WzTreeNodeDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    /**
     * 展示名（含 id 后缀）
     */
    private String label;

    /**
     * 值：叶子节点为具体 id（字符串），中间节点为分类标识
     */
    private String value;

    /**
     * 是否叶子（可选项）；序列化键固定为 isLeaf 以匹配前端字段名
     */
    @JsonProperty("isLeaf")
    private boolean leaf;

    private List<WzTreeNodeDTO> children;
}
