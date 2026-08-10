package org.gms.model.dto;

import lombok.Data;

/**
 * 整期配置复制请求：把 fromCycle 这一期(28天)的奖励配置整体复制为 toCycle。
 */
@Data
public class DailyCheckinCopyDTO {

    /** 源周期 */
    private Integer fromCycle;

    /** 目标周期 */
    private Integer toCycle;
}
