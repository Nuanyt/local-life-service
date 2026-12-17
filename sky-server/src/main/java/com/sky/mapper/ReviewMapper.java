package com.sky.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.sky.entity.Review;
import com.sky.vo.PendingReviewVO;
import com.sky.vo.ReviewStatisticsVO;
import com.sky.vo.ReviewVO;
import com.sky.vo.ScoreDistributionVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    /**
     * 查询评价列表（带平均分、菜品数、点赞数、这一单点了哪些菜）
     * <p>
     * 配合 PageHelper 分页，所以返回类型是 Page。
     * 条件都是可选的：全给 null 就是晒单广场（全部评价）
     *
     * @param userId        传了就是「我的评价」
     * @param orderId       传了就是查某个订单的评价
     * @param orderNumber   商家端按订单号模糊搜
     * @param currentUserId 当前登录用户id，用来算 liked（传 null 则 liked 恒为 0）
     */
    Page<ReviewVO> pageQueryReview(@Param("userId") Long userId,
                                   @Param("orderId") Long orderId,
                                   @Param("orderNumber") String orderNumber,
                                   @Param("currentUserId") Long currentUserId);

    /**
     * 分页查询「待评价」的订单：这个用户已完成的、但 review 表里还没有记录的订单
     * <p>
     * 用 not exists 而不是 left join + is null：语义更直白，也能用上 uk_order 索引
     */
    Page<PendingReviewVO> pageQueryPendingOrder(@Param("userId") Long userId);

    /**
     * 评价汇总：评价总数、菜品评分总条数、平均分
     * <p>
     * 一条 SQL 出来，用 left join 是为了「有评价但一条菜品明细都没有」时也能统计到评价数
     */
    ReviewStatisticsVO selectStatistics();

    /**
     * 星级分布：1~5 分各有多少条菜品评分
     */
    List<ScoreDistributionVO> selectScoreDistribution();

    /**
     * 统计某条评价的点赞数
     */
    @Select("select count(*) from review_like where review_id = #{reviewId}")
    Integer countLike(@Param("reviewId") Long reviewId);

    /**
     * 当前用户是否赞过某条评价
     */
    @Select("select count(*) from review_like where review_id = #{reviewId} and user_id = #{userId}")
    Integer countUserLike(@Param("reviewId") Long reviewId, @Param("userId") Long userId);

    /**
     * 点赞
     * <p>
     * 重复点赞会撞 uk_review_user 唯一索引并抛 DuplicateKeyException，
     * 由调用方翻译成「已经赞过了」——比先查再插更省事，也没有并发窗口
     */
    @Insert("insert into review_like(review_id, user_id, create_time) values(#{reviewId}, #{userId}, now())")
    void insertLike(@Param("reviewId") Long reviewId, @Param("userId") Long userId);

    /**
     * 取消点赞
     */
    @Delete("delete from review_like where review_id = #{reviewId} and user_id = #{userId}")
    void deleteLike(@Param("reviewId") Long reviewId, @Param("userId") Long userId);
}
