package org.gms.dao.entity;

import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 每日签到奖励明细（每一天可发放多个物品）。
 *
 * @author lee
 * @since 2024-09-19
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("daily_checkin_reward_grant")
public class DailyCheckinRewardGrantDO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 自增ID
     */
    @Id(keyType = KeyType.Auto)
    private Integer id;

    /**
     * 关联 daily_checkin_reward.id
     */
    private Integer rewardId;

    /**
     * 仅用于请求中按天定位奖励（不落库）：前端未带 rewardId 时由后端按 (day, cycle) 查找/创建
     */
    @Column(ignore = true)
    private Integer day;

    /**
     * 仅用于请求中按天定位奖励（不落库）
     */
    @Column(ignore = true)
    private Integer cycle;

    /**
     * 物品ID
     */
    private Integer itemId;

    /**
     * 数量
     */
    private Integer quantity;

    /**
     * 过期天数 0=永久
     */
    private Integer expireDays;

    /**
     * 领取所需最低等级（0=不限）
     */
    private Integer requireLevel;

    /**
     * 领取所需最低 VIP 等级（0=不限）
     */
    private Integer requireVip;

    /**
     * 排序
     */
    private Integer orderNum;
}
