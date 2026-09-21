package com.sky.controller.admin;

import com.sky.result.PageResult;
import com.sky.result.Result;
import com.sky.service.ReviewService;
import com.sky.vo.ReviewStatisticsVO;
import com.sky.vo.ReviewVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商家端的订单评价查看
 * <p>
 * 和 C 端共用同一份评价数据：商家看到的菜品评分、评价内容就是用户提交的那些，
 * 只是管理端不关心"自己有没有点过赞"，所以列表里不带 liked 的语义
 */
@RestController("adminReviewController")
@RequestMapping("/admin/review")
@Slf4j
@Api(tags = "B端-订单评价查看接口")
public class ReviewController {

    @Autowired
    private ReviewService reviewService;

    /**
     * 评价列表（按订单查看，每条带该订单各菜品的评分与评价内容）
     *
     * @param orderNumber 订单号，可选，支持模糊搜
     */
    @GetMapping("/page")
    @ApiOperation("订单评价分页查询")
    public Result<PageResult> page(int page, int pageSize,
                                   @RequestParam(value = "orderNumber", required = false) String orderNumber) {
        log.info("商家端查询评价：page={}，pageSize={}，orderNumber={}", page, pageSize, orderNumber);
        return Result.success(reviewService.pageQueryForAdmin(page, pageSize, orderNumber));
    }

    /**
     * 某个订单的评价详情（单个订单，按订单查看时用）
     * <p>
     * 第二个参数传 null：管理端的 liked 没有意义，不要拿员工id 去查用户点赞
     */
    @GetMapping("/order/{orderId}")
    @ApiOperation("查看某个订单的评价")
    public Result<ReviewVO> getByOrderId(@PathVariable("orderId") Long orderId) {
        return Result.success(reviewService.getByOrderId(orderId, null));
    }

    /**
     * 评价汇总：评价总数、菜品评分条数、平均分、星级分布
     */
    @GetMapping("/statistics")
    @ApiOperation("评价汇总")
    public Result<ReviewStatisticsVO> statistics() {
        return Result.success(reviewService.statistics());
    }
}
