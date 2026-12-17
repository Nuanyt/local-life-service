package com.sky.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.sky.constant.MessageConstant;
import com.sky.context.BaseContext;
import com.sky.dto.ReviewDTO;
import com.sky.dto.ReviewDishDTO;
import com.sky.entity.OrderDetail;
import com.sky.entity.Orders;
import com.sky.entity.Review;
import com.sky.entity.ReviewDish;
import com.sky.exception.ReviewBusinessException;
import com.sky.mapper.OrderDetailMapper;
import com.sky.mapper.OrderMapper;
import com.sky.mapper.ReviewDishMapper;
import com.sky.mapper.ReviewMapper;
import com.sky.result.PageResult;
import com.sky.service.ReviewService;
import com.sky.vo.OrderDishVO;
import com.sky.vo.PendingReviewVO;
import com.sky.vo.ReviewDishVO;
import com.sky.vo.ReviewLikeVO;
import com.sky.vo.ReviewStatisticsVO;
import com.sky.vo.ReviewVO;
import com.sky.vo.ScoreDistributionVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 订单评价（晒单）
 * <p>
 * 评分是**按菜品**打的：一次评价 = 1 条 {@code review}（整单内容 + 晒图）
 * + N 条 {@code review_dish}（用户选中的那几道菜的评分与评价）。
 * 用户没选的菜不会有明细记录，「不参与评分」是靠"没有记录"表达的，不用额外标记
 */
@Service
@Slf4j
public class ReviewServiceImpl implements ReviewService {

    @Autowired
    private ReviewMapper reviewMapper;
    @Autowired
    private ReviewDishMapper reviewDishMapper;
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private OrderDetailMapper orderDetailMapper;

    /**
     * 提交评价
     */
    @Override
    @Transactional
    public ReviewVO submit(ReviewDTO reviewDTO) {
        Long userId = BaseContext.getCurrentId();
        if (reviewDTO.getOrderId() == null) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_ORDER_NOT_FOUND);
        }

        //1、订单校验：得是自己的订单、而且已经完成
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

        //2、取出这一单的菜品（套餐明细的 dish_id 为空，不参与按菜品评分）
        Map<Long, OrderDetail> orderDishMap = listOrderDishMap(orders.getId());

        //3、校验这次提交的评分
        List<ReviewDishDTO> dishDTOList = checkDishScores(reviewDTO, orderDishMap);

        //4、一个订单只能评价一次
        if (reviewMapper.selectCount(new LambdaQueryWrapper<Review>()
                .eq(Review::getOrderId, orders.getId())) > 0) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_ALREADY_EXISTS);
        }

        //5、先落订单评价，再落菜品明细
        Review review = Review.builder()
                .orderId(orders.getId())
                .userId(userId)
                .content(reviewDTO.getContent())
                .images(joinImages(reviewDTO.getImages()))
                .status(1)
                .build();
        try {
            reviewMapper.insert(review);
        } catch (DuplicateKeyException e) {
            //上面第 4 步查过了，但两个人同时提交同一个订单时都会查到"没评过"，
            //最终靠 uk_order 唯一索引把后到的那条顶回去
            log.warn("重复评价被唯一索引拦下，orderId：{}", orders.getId());
            throw new ReviewBusinessException(MessageConstant.REVIEW_ALREADY_EXISTS);
        }

        //菜品名和份数从订单明细带过来存一份：菜品以后改名/删除，历史评价也能原样显示
        for (ReviewDishDTO dto : dishDTOList) {
            OrderDetail detail = orderDishMap.get(dto.getDishId());
            reviewDishMapper.insert(ReviewDish.builder()
                    .reviewId(review.getId())
                    .orderId(orders.getId())
                    .dishId(dto.getDishId())
                    .dishName(detail.getName())
                    .dishNumber(detail.getNumber() == null ? 1 : detail.getNumber())
                    .score(dto.getScore())
                    .content(dto.getContent())
                    .build());
        }
        log.info("用户{}评价了订单{}，给{}道菜打了分", userId, orders.getId(), dishDTOList.size());

        //统一走一次查询再返回：这样响应里的平均分、菜品明细等字段跟列表接口完全一致
        return getByOrderId(orders.getId(), userId);
    }

    /**
     * 查询某个订单的评价
     *
     * @param currentUserId 用来算 liked。用户端传当前用户id；**管理端必须传 null** ——
     *                      管理端登录的是员工，拿员工id 去查用户点赞会把员工当成用户
     */
    @Override
    public ReviewVO getByOrderId(Long orderId, Long currentUserId) {
        PageHelper.startPage(1, 1);
        Page<ReviewVO> page = reviewMapper.pageQueryReview(null, orderId, null, currentUserId);
        List<ReviewVO> list = page == null ? Collections.emptyList() : new ArrayList<>(page);
        if (list.isEmpty()) {
            return null;
        }
        fillImageList(list);
        fillDishReviews(list);
        return list.get(0);
    }

    /**
     * 晒单广场
     */
    @Override
    public PageResult pageQuerySquare(int pageNum, int pageSize) {
        return pageQuery(pageNum, pageSize, null, null, BaseContext.getCurrentId());
    }

    /**
     * 我的评价
     */
    @Override
    public PageResult pageQueryMine(int pageNum, int pageSize) {
        return pageQuery(pageNum, pageSize, BaseContext.getCurrentId(), null, BaseContext.getCurrentId());
    }

    /**
     * 商家端：按订单查看评价（可按订单号搜）
     * <p>
     * currentUserId 传 null：管理端登录的是员工，拿员工id 查用户点赞没有意义
     */
    @Override
    public PageResult pageQueryForAdmin(int pageNum, int pageSize, String orderNumber) {
        return pageQuery(pageNum, pageSize, null, orderNumber, null);
    }

    /**
     * 商家端：评价汇总（评价总数、菜品评分条数、平均分、星级分布）
     */
    @Override
    public ReviewStatisticsVO statistics() {
        ReviewStatisticsVO statistics = reviewMapper.selectStatistics();
        if (statistics == null) {
            statistics = new ReviewStatisticsVO();
        }

        //把没出现过的分数补成 0：前端画 1~5 分布条时就不用自己去补齐了
        Map<Integer, Long> countMap = reviewMapper.selectScoreDistribution().stream()
                .collect(Collectors.toMap(ScoreDistributionVO::getScore,
                        ScoreDistributionVO::getCount, (a, b) -> a));
        List<ScoreDistributionVO> distribution = new ArrayList<>();
        for (int score = 5; score >= 1; score--) {
            distribution.add(new ScoreDistributionVO(score, countMap.getOrDefault(score, 0L)));
        }
        statistics.setDistribution(distribution);
        return statistics;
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
        fillOrderDishes(list);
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

    /* ==================== 内部方法 ==================== */

    private PageResult pageQuery(int pageNum, int pageSize, Long userId, String orderNumber,
                                 Long currentUserId) {
        //分页参数兜底，避免前端传 0 或负数
        int page = pageNum <= 0 ? 1 : pageNum;
        int size = pageSize <= 0 ? 10 : Math.min(pageSize, 50);

        PageHelper.startPage(page, size);
        Page<ReviewVO> pageData = reviewMapper.pageQueryReview(userId, null, orderNumber, currentUserId);
        List<ReviewVO> list = pageData == null ? new ArrayList<>() : new ArrayList<>(pageData);
        fillImageList(list);
        fillDishReviews(list);
        long total = pageData == null ? 0 : pageData.getTotal();
        return new PageResult(total, list);
    }

    /**
     * 校验这一次提交的菜品评分
     * <p>
     * 最关键的是**越权校验**：只允许给"这一单里真的有"的菜品打分。
     * 否则用户随便传一个别的菜品id，就能给没买过的菜刷差评
     */
    private List<ReviewDishDTO> checkDishScores(ReviewDTO reviewDTO, Map<Long, OrderDetail> orderDishMap) {
        List<ReviewDishDTO> dishDTOList = reviewDTO.getDishes() == null
                ? new ArrayList<>() : reviewDTO.getDishes();

        //整单评价的兜底校验：内容和图都能空，但必须有东西
        boolean contentBlank = reviewDTO.getContent() == null || reviewDTO.getContent().trim().isEmpty();
        boolean imagesEmpty = reviewDTO.getImages() == null || reviewDTO.getImages().isEmpty();

        if (orderDishMap.isEmpty()) {
            //全是套餐的订单（明细里没有菜品）：没有菜可以打分，那就要求起码写点内容或传张图
            if (!dishDTOList.isEmpty()) {
                throw new ReviewBusinessException(MessageConstant.REVIEW_DISH_NOT_IN_ORDER);
            }
            if (contentBlank && imagesEmpty) {
                throw new ReviewBusinessException(MessageConstant.REVIEW_EMPTY_CONTENT);
            }
            return dishDTOList;
        }

        if (dishDTOList.isEmpty()) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_DISH_EMPTY);
        }

        Map<Long, Boolean> picked = new HashMap<>();
        for (ReviewDishDTO dto : dishDTOList) {
            if (dto.getDishId() == null || !orderDishMap.containsKey(dto.getDishId())) {
                throw new ReviewBusinessException(MessageConstant.REVIEW_DISH_NOT_IN_ORDER);
            }
            if (picked.put(dto.getDishId(), true) != null) {
                throw new ReviewBusinessException(MessageConstant.REVIEW_DISH_DUPLICATE);
            }
            if (dto.getScore() == null || dto.getScore() < 1 || dto.getScore() > 5) {
                throw new ReviewBusinessException(MessageConstant.REVIEW_SCORE_INVALID);
            }
            if (dto.getContent() != null && dto.getContent().length() > 500) {
                throw new ReviewBusinessException(MessageConstant.REVIEW_CONTENT_TOO_LONG);
            }
        }
        //整单内容超长也挡掉，别到数据库那层被静默截断
        if (reviewDTO.getContent() != null && reviewDTO.getContent().length() > 500) {
            throw new ReviewBusinessException(MessageConstant.REVIEW_CONTENT_TOO_LONG);
        }
        return dishDTOList;
    }

    /**
     * 取这一单的菜品明细，按 dishId 建索引（套餐明细 dish_id 为空，直接跳过）
     */
    private Map<Long, OrderDetail> listOrderDishMap(Long orderId) {
        List<OrderDetail> details = orderDetailMapper.selectList(
                new LambdaQueryWrapper<OrderDetail>().eq(OrderDetail::getOrderId, orderId));
        Map<Long, OrderDetail> map = new LinkedHashMap<>();
        for (OrderDetail detail : details) {
            if (detail.getDishId() != null) {
                map.put(detail.getDishId(), detail);
            }
        }
        return map;
    }

    /**
     * 批量填充菜品评分明细
     * <p>
     * 一次把这一页所有评价的明细查回来再分组，不要在循环里逐条查库
     */
    private void fillDishReviews(List<ReviewVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Long> reviewIds = list.stream().map(ReviewVO::getId).collect(Collectors.toList());
        List<ReviewDish> allDishes = reviewDishMapper.selectList(
                new LambdaQueryWrapper<ReviewDish>()
                        .in(ReviewDish::getReviewId, reviewIds)
                        .orderByAsc(ReviewDish::getId));

        Map<Long, List<ReviewDishVO>> grouped = new HashMap<>();
        for (ReviewDish dish : allDishes) {
            grouped.computeIfAbsent(dish.getReviewId(), k -> new ArrayList<>())
                    .add(ReviewDishVO.builder()
                            .dishId(dish.getDishId())
                            .dishName(dish.getDishName())
                            .dishNumber(dish.getDishNumber())
                            .score(dish.getScore())
                            .content(dish.getContent())
                            .build());
        }
        for (ReviewVO vo : list) {
            vo.setDishReviews(grouped.getOrDefault(vo.getId(), new ArrayList<>()));
        }
    }

    /**
     * 批量填充待评价订单的菜品清单
     */
    private void fillOrderDishes(List<PendingReviewVO> list) {
        if (list == null || list.isEmpty()) {
            return;
        }
        List<Long> orderIds = list.stream().map(PendingReviewVO::getOrderId).collect(Collectors.toList());
        List<OrderDetail> allDetails = orderDetailMapper.selectList(
                new LambdaQueryWrapper<OrderDetail>()
                        .in(OrderDetail::getOrderId, orderIds)
                        .isNotNull(OrderDetail::getDishId)
                        .orderByAsc(OrderDetail::getId));

        Map<Long, List<OrderDishVO>> grouped = new HashMap<>();
        for (OrderDetail detail : allDetails) {
            grouped.computeIfAbsent(detail.getOrderId(), k -> new ArrayList<>())
                    .add(OrderDishVO.builder()
                            .dishId(detail.getDishId())
                            .dishName(detail.getName())
                            .image(detail.getImage())
                            .dishNumber(detail.getNumber() == null ? 1 : detail.getNumber())
                            .build());
        }
        for (PendingReviewVO vo : list) {
            vo.setDishes(grouped.getOrDefault(vo.getOrderId(), new ArrayList<>()));
        }
    }

    /**
     * 把数据库里的逗号分隔图片串拆成列表，前端直接遍历就行
     */
    private void fillImageList(List<ReviewVO> list) {
        for (ReviewVO vo : list) {
            if (vo != null) {
                vo.setImageList(splitImages(vo.getImages()));
            }
        }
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
