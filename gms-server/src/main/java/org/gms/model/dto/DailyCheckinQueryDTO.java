package org.gms.model.dto;

import lombok.Data;

import java.util.Date;

/**
 * 每日签到领取日志查询条件（含分页）。
 */
@Data
public class DailyCheckinQueryDTO {

    /** 角色ID（精确） */
    private Integer charId;

    /** 角色名（模糊） */
    private String charName;

    /** 领取起始时间 */
    private Date startTime;

    /** 领取结束时间 */
    private Date endTime;

    /** 周期编号（不传则统计全部） */
    private Integer cycle;

    /** 页码，从 1 开始 */
    private int page = 1;

    /** 每页条数 */
    private int size = 20;
}
