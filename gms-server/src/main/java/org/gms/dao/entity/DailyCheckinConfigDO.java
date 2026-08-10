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
 * 每日签到全局配置（单行，id=1）。
 *
 * @author lee
 * @since 2024-09-19
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("daily_checkin_config")
public class DailyCheckinConfigDO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 主键（固定为 1）
     */
    @Id(keyType = KeyType.Auto)
    private Integer id;

    /**
     * 是否已上架（全部 28 天配置完成且管理员确认发布）：0=未上架 1=已上架
     */
    private Integer published;

    /**
     * 最近一次上架/下架时间
     */
    private Date updatedAt;
}
