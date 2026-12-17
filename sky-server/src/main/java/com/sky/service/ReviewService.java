package com.sky.service;

import com.sky.dto.ReviewDTO;
import com.sky.result.PageResult;
import com.sky.vo.ReviewLikeVO;
import com.sky.vo.ReviewStatisticsVO;
import com.sky.vo.ReviewVO;

public interface ReviewService {

    /**
     * 提交评价（晒单）
     * <p>
     * 只有「自己的」且「已完成」的订单能评价，一个订单只能评价一次
     *
     * @param reviewDTO 评价内容
     * @return 提交后的评价
     */
    ReviewVO submit(ReviewDTO reviewDTO);

    /**
     * 查询某个订单的评价（没评价过返回 null）
     * <p>
     * 订单详情页拿它判断"已评价/去评价"
     *
     * @param orderId       订单id
     * @param currentUserId 算 liked 用。用户端传当前用户id；管理端传 null
     *                      （管理端登录的是员工，员工id 拿去查用户点赞语义不对）
     */
    ReviewVO getByOrderId(Long orderId, Long currentUserId);

    /**
     * 晒单广场：全部评价，按时间倒序
     */
    PageResult pageQuerySquare(int page, int pageSize);

    /**
     * 我的评价
     */
    PageResult pageQueryMine(int page, int pageSize);

    /**
     * 待评价的订单（已完成、还没评价过）
     * <p>
     * 写评价页进来先看这个列表，选一单再填内容；
     * 返回的每一项都带着这一单的菜品清单，用户从中挑几道菜分别打分
     */
    PageResult pageQueryPendingOrder(int page, int pageSize);

    /**
     * 商家端：按订单查看评价（可按订单号搜），每条都带菜品级评分明细
     */
    PageResult pageQueryForAdmin(int page, int pageSize, String orderNumber);

    /**
     * 商家端：评价汇总（评价总数、菜品评分条数、平均分、星级分布）
     */
    ReviewStatisticsVO statistics();

    /**
     * 给评价点赞
     *
     * @param reviewId 评价id
     * @return 点赞后的最新状态
     */
    ReviewLikeVO like(Long reviewId);

    /**
     * 取消给评价点赞
     *
     * @param reviewId 评价id
     * @return 取消后的最新状态
     */
    ReviewLikeVO unlike(Long reviewId);
}
