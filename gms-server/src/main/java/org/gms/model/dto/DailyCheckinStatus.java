package org.gms.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 每日签到上架状态。
 */
@Data
@AllArgsConstructor
public class DailyCheckinStatus {
    /** 是否已上架（全部 28 天配置完成且管理员确认发布）。 */
    private boolean published;
    /** 当前已配置的天数（当前生效周期）。 */
    private int configuredDays;
}
