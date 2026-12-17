package com.sky.controller.user;

import com.sky.annotation.RateLimit;
import com.sky.result.Result;
import com.sky.service.CouponService;
import com.sky.vo.CouponVO;
import com.sky.vo.UserCouponVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户端优惠券
 */
@RestController("userCouponController")
@RequestMapping("/user/coupon")
@Api(tags = "用户端优惠券接口")
@Slf4j
public class CouponController {

    @Autowired
    private CouponService couponService;

    /**
     * 领券中心
     *
     * @return
     */
    @GetMapping("/list")
    @ApiOperation("领券中心列表")
    public Result<List<CouponVO>> list() {
        List<CouponVO> list = couponService.listAvailable();
        return Result.success(list);
    }

    /**
     * 领取优惠券
     *
     * @param couponId
     * @return
     */
    @PostMapping("/receive/{couponId}")
    @ApiOperation("领取优惠券")
    //领券是抢购类操作，按用户限一下，同一个人每秒最多 5 次
    @RateLimit(qps = 5, dimension = RateLimit.Dimension.USER_ID, key = "receiveCoupon")
    public Result receive(@PathVariable Long couponId) {
        log.info("用户领取优惠券：{}", couponId);
        couponService.receive(couponId);
        return Result.success();
    }

    /**
     * 我的优惠券
     *
     * @return
     */
    @GetMapping("/my")
    @ApiOperation("我的优惠券")
    public Result<List<UserCouponVO>> my() {
        List<UserCouponVO> list = couponService.listMine();
        return Result.success(list);
    }
}
