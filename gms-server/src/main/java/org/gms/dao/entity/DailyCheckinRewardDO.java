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
 * 每日签到奖励（按天，1..28）。
 *
 * @author lee
 * @since 2024-09-19
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("daily_checkin_reward")
public class DailyCheckinRewardDO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 自增ID
     */
    @Id(keyType = KeyType.Auto)
    private Integer id;

    /**
     * 签到天数（1..28）
     */
    private Integer day;

    /**
     * 该天在客户端显示的图标物品ID
     */
    private Integer iconItemId;

    /**
     * 签到发放的金币数
     */
    private Integer mesos;

    /**
     * 扩容栏位类型 0=无 1=Equip 2=Use 3=Set-up 4=Etc 5=Cash
     */
    private Integer slotType;

    /**
     * 扩容栏位数量
     */
    private Integer slotCount;

    /**
     * 周期编号（每 28 天为一期，默认 1）
     */
    private Integer cycle;

    /**
     * 备注
     */
    private String comment;

    /**
     * 该天奖励明细数量（仅供前端判断是否显示“重置”，不入库）
     */
    @Column(ignore = true)
    private Integer grantCount;
}
