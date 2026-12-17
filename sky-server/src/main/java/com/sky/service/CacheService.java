package com.sky.service;

/**
 * 缓存清理业务层
 * <p>
 * 管理端改动数据后统一从这里清理缓存，Key 与清理逻辑都收敛在本层，
 * 避免在各个 Controller 里重复写 RedisTemplate 和缓存 Key
 */
public interface CacheService {

    /**
     * 清理指定分类的菜品缓存
     *
     * @param categoryId 分类id
     */
    void cleanDishCache(Long categoryId);

    /**
     * 清理全部菜品缓存
     * 菜品被修改、删除、起停售时无法定位到具体分类，直接整片清理
     */
    void cleanAllDishCache();

    /**
     * 清理全部套餐缓存
     */
    void cleanSetmealCache();

    /**
     * 清理全部分类缓存
     */
    void cleanCategoryCache();
}
