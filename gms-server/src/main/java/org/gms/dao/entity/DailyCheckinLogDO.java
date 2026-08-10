package org.gms.dao.entity;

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
 * 每日签到领取日志。
 *
 * <p>记录玩家每次成功领取签到奖励的行为，供 GMS 后台「领取日志」分页查询与统计。
 * 写入逻辑由游戏端在玩家领取时调用（DailyCheckinHandler 领取成功后写入，仅入库不打印控制台）。
 *
 * @author lee
 * @since 2024-09-19
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("daily_checkin_log")
public class DailyCheckinLogDO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 自增ID
     */
    @Id(keyType = KeyType.Auto)
    private Long id;

    /**
     * 角色ID
     */
    private Integer charId;

    /**
     * 角色名
     */
    private String charName;

    /**
     * 领取时客户端 IP
     */
    private String ip;

    /**
     * 领取的是第几天（1..28）
     */
    private Integer day;

    /**
     * 所属周期编号
     */
    private Integer cycle;

    /**
     * 领取时间
     */
    private java.util.Date claimTime;
}
