package com.sky.service;

import com.sky.vo.DishLikeVO;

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
}
