package com.sky.service;

import com.sky.dto.CouponDTO;
import com.sky.dto.CouponPageQueryDTO;
import com.sky.entity.Coupon;
import com.sky.result.PageResult;
import com.sky.vo.CouponVO;
import com.sky.vo.UserCouponVO;

import java.util.List;

public interface CouponService {

    /**
     * 管理端：新增优惠券
     *
     * @param couponDTO
     */
    void save(CouponDTO couponDTO);

    /**
     * 管理端：优惠券分页查询
     *
     * @param couponPageQueryDTO
     * @return
     */
    PageResult pageQuery(CouponPageQueryDTO couponPageQueryDTO);

    /**
     * 管理端：根据id查询优惠券
     *
     * @param id
     * @return
     */
    Coupon getById(Long id);

    /**
     * 管理端：修改优惠券
     *
     * @param couponDTO
     */
    void update(CouponDTO couponDTO);

    /**
     * 管理端：启用或停用优惠券
     *
     * @param status
     * @param id
     */
    void startOrStop(Integer status, Long id);

    /**
     * 管理端：删除优惠券
     *
     * @param id
     */
    void delete(Long id);

    /**
     * 用户端：领券中心列表，并标记当前用户是否已经领过
     *
     * @return
     */
    List<CouponVO> listAvailable();

    /**
     * 用户端：领取优惠券
     *
     * @param couponId
     */
    void receive(Long couponId);

    /**
     * 用户端：我的优惠券
     *
     * @return
     */
    List<UserCouponVO> listMine();
}
