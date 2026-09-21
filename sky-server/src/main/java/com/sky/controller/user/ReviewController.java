package com.sky.controller.user;

import com.sky.context.BaseContext;
import com.sky.dto.ReviewDTO;
import com.sky.result.PageResult;
import com.sky.result.Result;
import com.sky.service.ReviewService;
import com.sky.vo.ReviewLikeVO;
import com.sky.vo.ReviewVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController("userReviewController")
@RequestMapping("/user/review")
@Slf4j
@Api(tags = "C端-订单评价与晒单接口")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;

    /**
     * 提交评价（晒单）
     */
    @PostMapping
    @ApiOperation("提交评价")
    public Result<ReviewVO> submit(@RequestBody ReviewDTO reviewDTO) {
        log.info("提交评价：{}", reviewDTO);
        return Result.success(reviewService.submit(reviewDTO));
    }

    /**
     * 查询某个订单的评价（没评价过返回 null，前端据此显示「去评价」还是「已评价」）
     */
    @GetMapping("/order/{orderId}")
    @ApiOperation("查询订单的评价")
    public Result<ReviewVO> getByOrderId(@PathVariable("orderId") Long orderId) {
        return Result.success(reviewService.getByOrderId(orderId, BaseContext.getCurrentId()));
    }

    /**
     * 晒单广场
     */
    @GetMapping("/list")
    @ApiOperation("晒单广场（全部评价）")
    public Result<PageResult> list(int page, int pageSize) {
        return Result.success(reviewService.pageQuerySquare(page, pageSize));
    }

    /**
     * 我的评价
     */
    @GetMapping("/my")
    @ApiOperation("我的评价")
    public Result<PageResult> my(int page, int pageSize) {
        return Result.success(reviewService.pageQueryMine(page, pageSize));
    }

    /**
     * 待评价的订单（已完成、还没评价过）
     */
    @GetMapping("/pending")
    @ApiOperation("待评价的订单")
    public Result<PageResult> pending(int page, int pageSize) {
        return Result.success(reviewService.pageQueryPendingOrder(page, pageSize));
    }

    /**
     * 给评价点赞
     */
    @PostMapping("/like/{reviewId}")
    @ApiOperation("评价点赞")
    public Result<ReviewLikeVO> like(@PathVariable("reviewId") Long reviewId) {
        return Result.success(reviewService.like(reviewId));
    }

    /**
     * 取消评价点赞
     */
    @DeleteMapping("/like/{reviewId}")
    @ApiOperation("取消评价点赞")
    public Result<ReviewLikeVO> unlike(@PathVariable("reviewId") Long reviewId) {
        return Result.success(reviewService.unlike(reviewId));
    }
}
