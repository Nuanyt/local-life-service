package com.sky.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.sky.constant.MessageConstant;
import com.sky.context.BaseContext;
import com.sky.dto.ReviewDTO;
import com.sky.entity.Orders;
import com.sky.entity.Review;
import com.sky.exception.ReviewBusinessException;
import com.sky.mapper.OrderMapper;
import com.sky.mapper.ReviewMapper;
import com.sky.result.PageResult;
import com.sky.service.ReviewService;
import com.sky.vo.PendingReviewVO;
import com.sky.vo.ReviewLikeVO;
import com.sky.vo.ReviewVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 订单评价（晒单）
 */
@Service
@Slf4j
public class ReviewServiceImpl implements ReviewService {

    @Autowired
    private ReviewMapper reviewMapper;
    @Autowired
    private OrderMapper orderMapper;

    /**
     * 提交评价
     */
    @Override
    public ReviewVO submit(ReviewDTO reviewDTO) {
        Long userId = BaseContext.getCurrentId();

        //1、先把参数校验清楚：评分、内容、图片
        checkSubmitParam(reviewDTO);

        //2、订单校验：得是自己的订单、而且已经完成
        //   这里不用查询构造器一次判完，分开判是为了给出"到底哪不对"的提示
        Orders orders = orderMapper.selectById(reviewDTO.getOrderId());
        if (orders == null) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_ORDER_NOT_FOUND);
        }
        if (!userId.equals(orders.getUserId())) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_NOT_BELONG_TO_USER);
        }
        if (!Orders.COMPLETED.equals(orders.getStatus())) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_ORDER_STATUS_ERROR);
        }

        //3、一个订单只能评价一次
        if (reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, reviewDTO.getOrderId())) > 0) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_ALREADY_EXISTS);
        }

        //4、落库。图片存成逗号分隔的字符串
        Review review = Review.builder()
                .orderId(reviewDTO.getOrderId())
                .userId(userId)
                .score(reviewDTO.getScore())
                .content(reviewDTO.getContent())
                .images(joinImages(reviewDTO.getImages()))
                .status(1)
                .build();
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            //上面第 3 步查过了，但两个人同时提交同一个订单时都会查到"没评过"，
            //最终靠 uk_order 唯一索引把后到的那条顶回去
            log.warn("重复评价被唯一索引拦下，orderId：{}", reviewDTO.getOrderId());
            throw new ReviewBusinessException(MessageConstant.REVIEW_ALREADY_EXISTS);
        }
        log.info("用户{}评价了订单{}，评价id{}", userId, review.getOrderId(), review.getId());

        //统一走一次查询再返回：这样响应里的点赞数、菜品名等字段跟列表接口完全一致，不会这边有那边空
        return getByOrderId(review.getOrderId());
    }

    /**
     * 查询某个订单的评价
     */
    @Override
    public ReviewVO getByOrderId(Long orderId) {
        Long userId = BaseContext.getCurrentId();
        PageHelper.startPage(1, 1);
        Page<ReviewVO> page = reviewMapper.pageQueryReview(null, orderId, userId);
        List<ReviewVO> list = page == null ? Collections.emptyList() : new ArrayList<>(page);
        return list.isEmpty() ? null : fillImageList(list.get(0));
    }

    /**
     * 晒单广场
     */
    @Override
    public PageResult pageQuerySquare(int pageNum, int pageSize) {
        return pageQuery(pageNum, pageSize, null);
    }

    /**
     * 我的评价
     */
    @Override
    public PageResult pageQueryMine(int pageNum, int pageSize) {
        return pageQuery(pageNum, pageSize, BaseContext.getCurrentId());
    }

    /**
     * 待评价的订单
     */
    @Override
    public PageResult pageQueryPendingOrder(int pageNum, int pageSize) {
        int page = pageNum <= 0 ? 1 : pageNum;
        int size = pageSize <= 0 ? 10 : Math.min(pageSize, 50);

        PageHelper.startPage(page, size);
        Page<PendingReviewVO> pageData = reviewMapper.pageQueryPendingOrder(BaseContext.getCurrentId());
        List<PendingReviewVO> list = pageData == null ? new ArrayList<>() : new ArrayList<>(pageData);
        long total = pageData == null ? 0 : pageData.getTotal();
        return new PageResult(total, list);
    }

    /**
     * 点赞
     */
    @Override
    public ReviewLikeVO like(Long reviewId) {
        Long userId = BaseContext.getCurrentId();
        checkReviewExist(reviewId);
        try {
            reviewMapper.insertLike(reviewId, userId);
        } catch (DuplicateKeyException e) {
            //已经赞过了：不是错误，直接返回当前状态即可（幂等）
            log.info("用户{}重复点赞评价{}，忽略", userId, reviewId);
        }
        return buildLikeVO(reviewId, userId);
    }

    /**
     * 取消点赞
     */
    @Override
    public ReviewLikeVO unlike(Long reviewId) {
        Long userId = BaseContext.getCurrentId();
        checkReviewExist(reviewId);
        //没赞过时 delete 影响 0 行，不报错（幂等）
        reviewMapper.deleteLike(reviewId, userId);
        return buildLikeVO(reviewId, userId);
    }

    /* ==================== 工具方法 ==================== */

    private PageResult pageQuery(int pageNum, int pageSize, Long userId) {
        //分页参数兜底，避免前端传 0 或负数
        int page = pageNum <= 0 ? 1 : pageNum;
        int size = pageSize <= 0 ? 10 : Math.min(pageSize, 50);

        PageHelper.startPage(page, size);
        Page<ReviewVO> pageData = reviewMapper.pageQueryReview(userId, null, BaseContext.getCurrentId());
        List<ReviewVO> list = pageData == null
                ? new ArrayList<>() : pageData.stream().map(this::fillImageList).collect(Collectors.toList());
        long total = pageData == null ? 0 : pageData.getTotal();
        return new PageResult(total, list);
    }

    /**
     * 把数据库里的逗号分隔图片串拆成列表，前端直接遍历就行
     */
    private ReviewVO fillImageList(ReviewVO vo) {
        if (vo == null) {
            return null;
        }
        vo.setImageList(splitImages(vo.getImages()));
        return vo;
    }

    private ReviewLikeVO buildLikeVO(Long reviewId, Long userId) {
        return ReviewLikeVO.builder()
                .reviewId(reviewId)
                .likeCount(reviewMapper.countLike(reviewId))
                .liked(reviewMapper.countUserLike(reviewId, userId) > 0)
                .build();
    }

    private void checkReviewExist(Long reviewId) {
        if (reviewId == null || reviewMapper.selectById(reviewId) == null) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_NOT_FOUND);
        }
    }

    private void checkSubmitParam(ReviewDTO reviewDTO) {
        if (reviewDTO.getOrderId() == null) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_ORDER_NOT_FOUND);
        }
        if (reviewDTO.getScore() == null || reviewDTO.getScore() < 1 || reviewDTO.getScore() > 5) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_SCORE_INVALID);
        }
        boolean contentBlank = reviewDTO.getContent() == null || reviewDTO.getContent().trim().isEmpty();
        boolean imagesEmpty = reviewDTO.getImages() == null || reviewDTO.getImages().isEmpty();
        if (contentBlank && imagesEmpty) {
            //纯打分和纯晒图都允许，但两个都空就不算一条评价了
            throw new ReviewBusinessException(MessageConstant.REVIEW_EMPTY_CONTENT);
        }
        if (reviewDTO.getContent() != null && reviewDTO.getContent().length() > 500) {
            //超长直接报错，别让它到数据库那层被截断（截断是静默的，用户根本不知道）
            throw new ReviewBusinessException(MessageConstant.REVIEW_CONTENT_TOO_LONG);
        }
    }

    private String joinImages(List<String> images) {
        if (images == null || images.isEmpty()) {
            return null;
        }
        return images.stream()
                .filter(url -> url != null && !url.trim().isEmpty())
                .collect(Collectors.joining(","));
    }

    private List<String> splitImages(String images) {
        if (images == null || images.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return Arrays.stream(images.split(","))
                .map(String::trim)
                .filter(url -> !url.isEmpty())
                .collect(Collectors.toList());
    }
}
