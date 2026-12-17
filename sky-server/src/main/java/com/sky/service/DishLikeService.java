package com.sky.service;

import com.sky.vo.DishLikeVO;

import java.util.List;

public interface DishLikeService {

    /**
     * 给菜品点赞
     *
     * @param dishId 菜品id
     * @return 点赞之后的最新状态
     */
    DishLikeVO like(Long dishId);

    /**
     * 取消点赞
     *
     * @param dishId 菜品id
     * @return 取消之后的最新状态
     */
    DishLikeVO unlike(Long dishId);

    /**
     * 查询当前用户对某道菜的点赞状态
     *
     * @param dishId 菜品id
     * @return 当前状态
     */
    DishLikeVO status(Long dishId);

    /**
     * 批量查询点赞状态
     * <p>
     * 列表页（菜单、点赞页）一屏有几十道菜，逐个调单查接口会把前端打成一串请求，
     * 所以提供一个批量接口，一次把 status + likeCount 都带回来
     *
     * @param dishIds 菜品id集合
     * @return 与入参顺序一致的点赞状态列表
     */
    List<DishLikeVO> listStatus(List<Long> dishIds);
}
