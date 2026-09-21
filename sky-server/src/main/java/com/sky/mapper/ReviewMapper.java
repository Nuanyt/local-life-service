package com.sky.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.sky.entity.Review;
import com.sky.vo.PendingReviewVO;
import com.sky.vo.ReviewVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ReviewMapper extends BaseMapper<Review> {

    /**
     * 查询评价列表（带点赞数、当前用户是否已赞、这一单点了哪些菜）
     * <p>
     * 配合 PageHelper 分页，所以返回类型是 Page。
     * 三个条件都是可选的：都给 null 就是晒单广场（全部评价）
     *
     * @param userId        传了就是「我的评价」
     * @param orderId       传了就是查某个订单的评价
     * @param currentUserId 当前登录用户id，用来算 liked（传 null 则 liked 恒为 0）
     */
    Page<ReviewVO> pageQueryReview(@Param("userId") Long userId,
                                   @Param("orderId") Long orderId,
                                   @Param("currentUserId") Long currentUserId);

    /**
     * 分页查询「待评价」的订单：这个用户已完成的、但 review 表里还没有记录的订单
     * <p>
     * 用 not exists 而不是 left join + is null：语义更直白，也能用上 uk_order 索引
     */
    Page<PendingReviewVO> pageQueryPendingOrder(@Param("userId") Long userId);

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
