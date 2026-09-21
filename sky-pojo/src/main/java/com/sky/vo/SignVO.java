package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 签到状态与结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SignVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //用户id
    private Long userId;

    //今天是否已签到
    private Boolean signed;

    //连续签到天数
    private Integer streak;

    //本次签到获得的积分（已签到时为 0）
    private Integer todayGain;

    //当前积分余额
    private Integer balance;

    //本月每天的签到标记（1 已签 / 0 未签，长度 = 当月天数，下标 0 对应 1 号）
    private List<Integer> monthSigns;
}
