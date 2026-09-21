package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 评价点赞结果
 * <p>
 * 点赞 / 取消点赞都返回它，前端拿到的永远是操作后的最新状态
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewLikeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //评价id
    private Long reviewId;

    //当前用户是否已点赞
    private Boolean liked;

    //点赞总数
    private Integer likeCount;
}
