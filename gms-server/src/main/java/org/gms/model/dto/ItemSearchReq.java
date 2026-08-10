package org.gms.model.dto;

import lombok.Data;

/**
 * 物品检索请求。
 */
@Data
public class ItemSearchReq {
    /** 关键词：可为物品ID片段或名称片段 */
    private String keyword;
    /** 返回数量上限，默认 50 */
    private Integer limit;
}
