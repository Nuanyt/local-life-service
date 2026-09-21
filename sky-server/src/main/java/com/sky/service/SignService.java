package com.sky.service;

import com.sky.entity.PointsGift;
import com.sky.entity.UserPoints;
import com.sky.vo.SignVO;

import java.util.List;

/**
 * 每日签到与积分服务
 */
public interface SignService {

    /**
     * 每日签到
     * <p>
     * 同一天重复签到不重复发分（幂等），直接返回当前签到状态
     */
    SignVO sign();

    /**
     * 查询签到状态：今天是否已签、连续天数、本月签到日历、积分余额
     */
    SignVO status();

    /**
     * 可兑换的奖励列表（启用中）
     */
    List<PointsGift> listGifts();

    /**
     * 积分兑换奖励
     * <p>
     * 扣积分 -> 扣库存 -> 按类型发放（券直接发券 / 礼品、菜品写待发放记录）
     */
    void exchange(Long giftId);

    /**
     * 我的积分流水（按时间倒序）
     */
    List<UserPoints> listPoints();
}
