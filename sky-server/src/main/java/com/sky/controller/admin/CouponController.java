package com.sky.controller.admin;

import com.sky.dto.CouponDTO;
import com.sky.dto.CouponPageQueryDTO;
import com.sky.entity.Coupon;
import com.sky.result.PageResult;
import com.sky.result.Result;
import com.sky.service.CouponService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 优惠券管理
 */
@RestController
@RequestMapping("/admin/coupon")
@Api(tags = "优惠券管理接口")
@Slf4j
public class CouponController {

    @Autowired
    private CouponService couponService;

    /**
     * 新增优惠券
     *
     * @param couponDTO
     * @return
     */
    @PostMapping
    @ApiOperation("新增优惠券")
    public Result save(@RequestBody CouponDTO couponDTO) {
        log.info("新增优惠券：{}", couponDTO);
        couponService.save(couponDTO);
        return Result.success();
    }

    /**
     * 优惠券分页查询
     *
     * @param couponPageQueryDTO
     * @return
     */
    @GetMapping("/page")
    @ApiOperation("优惠券分页查询")
    public Result<PageResult> page(CouponPageQueryDTO couponPageQueryDTO) {
        log.info("优惠券分页查询：{}", couponPageQueryDTO);
        PageResult pageResult = couponService.pageQuery(couponPageQueryDTO);
        return Result.success(pageResult);
    }

    /**
     * 根据id查询优惠券
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    @ApiOperation("根据id查询优惠券")
    public Result<Coupon> getById(@PathVariable Long id) {
        Coupon coupon = couponService.getById(id);
        return Result.success(coupon);
    }

    /**
     * 修改优惠券
     *
     * @param couponDTO
     * @return
     */
    @PutMapping
    @ApiOperation("修改优惠券")
    public Result update(@RequestBody CouponDTO couponDTO) {
        log.info("修改优惠券：{}", couponDTO);
        couponService.update(couponDTO);
        return Result.success();
    }

    /**
     * 启用或停用优惠券
     *
     * @param status
     * @param id
     * @return
     */
    @PostMapping("/status/{status}")
    @ApiOperation("启用或停用优惠券")
    public Result startOrStop(@PathVariable Integer status, Long id) {
        log.info("启用或停用优惠券：status={}, id={}", status, id);
        couponService.startOrStop(status, id);
        return Result.success();
    }

    /**
     * 删除优惠券
     *
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    @ApiOperation("删除优惠券")
    public Result delete(@PathVariable Long id) {
        log.info("删除优惠券：{}", id);
        couponService.delete(id);
        return Result.success();
    }
}
