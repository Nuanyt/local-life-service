package com.sky.task;

import com.sky.entity.Category;
import com.sky.service.CategoryService;
import com.sky.service.DishService;
import com.sky.service.SetmealService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 缓存预热任务：项目启动完成后，把首页要用到的分类、菜品、套餐提前写进 Redis
 * <p>
 * 这样用户第一次访问首页时就不需要查数据库了。
 * 预热失败只记录日志、不影响项目启动，因为缓存未命中时本来就会回源数据库。
 */
@Component
@Slf4j
public class CacheWarmUpTask implements CommandLineRunner {

    /**
     * 分类类型：1-菜品分类 2-套餐分类
     */
    private static final Integer DISH_CATEGORY = 1;
    private static final Integer SETMEAL_CATEGORY = 2;

    @Autowired
    private CategoryService categoryService;
    @Autowired
    private DishService dishService;
    @Autowired
    private SetmealService setmealService;

    @Override
    public void run(String... args) {
        long start = System.currentTimeMillis();
        try {
            //1、预热首页分类
            List<Category> dishCategories = categoryService.listWithCache(DISH_CATEGORY);
            List<Category> setmealCategories = categoryService.listWithCache(SETMEAL_CATEGORY);

            //2、预热每个菜品分类下的起售菜品
            for (Category category : dishCategories) {
                dishService.listWithCache(category.getId());
            }

            //3、预热每个套餐分类下的起售套餐
            for (Category category : setmealCategories) {
                setmealService.listWithCache(category.getId());
            }

            log.info("缓存预热完成：菜品分类{}个、套餐分类{}个，耗时{}毫秒",
                    dishCategories.size(), setmealCategories.size(), System.currentTimeMillis() - start);
        } catch (Exception e) {
            //预热失败不影响项目启动，缓存未命中时会自动回源数据库
            log.error("缓存预热失败，不影响项目启动", e);
        }
    }
}
