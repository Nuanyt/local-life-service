package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 运营访问统计（PV / UV）
 * <p>
 * 趋势给图用（逗号分隔，与其它报表 VO 保持一致），todayPv/todayUv 给工作台卡片直接显示
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UvReportVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //日期，以逗号分隔，例如：2026-09-16,2026-09-17,2026-09-18
    private String dateList;

    //每日访问量 PV，以逗号分隔，例如：120,135,180
    private String pvList;

    //每日独立访客 UV，以逗号分隔，例如：30,35,42
    private String uvList;

    //今日 PV
    private Long todayPv;

    //今日 UV
    private Long todayUv;
}
