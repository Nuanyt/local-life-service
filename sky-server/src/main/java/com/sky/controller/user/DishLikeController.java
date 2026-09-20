package com.sky.controller.user;

import com.sky.result.Result;
import com.sky.service.DishLikeService;
import com.sky.vo.DishLikeVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController("userDishLikeController")
@RequestMapping("/user/dishLike")
@Slf4j
@Api(tags = "C端-菜品点赞接口")
public class DishLikeController {

    @Autowired
    private DishLikeService dishLikeService;

    /**
     * 点赞
     *
     * @param dishId 菜品id
     * @return 点赞之后的最新状态
     */
    @PostMapping("/{dishId}")
    @ApiOperation("菜品点赞")
    public Result<DishLikeVO> like(@PathVariable("dishId") Long dishId) {
        log.info("菜品点赞：{}", dishId);
        return Result.success(dishLikeService.like(dishId));
    }

    /**
     * 取消点赞
     *
     * @param dishId 菜品id
     * @return 取消之后的最新状态
     */
    @DeleteMapping("/{dishId}")
    @ApiOperation("取消菜品点赞")
    public Result<DishLikeVO> unlike(@PathVariable("dishId") Long dishId) {
        log.info("取消菜品点赞：{}", dishId);
        return Result.success(dishLikeService.unlike(dishId));
    }

    /**
     * 查询当前用户对某道菜的点赞状态
     *
     * @param dishId 菜品id
     * @return 当前状态
     */
    @GetMapping("/{dishId}")
    @ApiOperation("查询菜品点赞状态")
    public Result<DishLikeVO> status(@PathVariable("dishId") Long dishId) {
        return Result.success(dishLikeService.status(dishId));
    }

    /**
     * 批量查询点赞状态
     * <p>
     * 路径用 /status 这个字面量：Spring MVC 里字面量路径比 /{dishId} 这种路径变量更具体，
     * 会优先匹配到本方法，不会被当成 dishId="status"
     *
     * @param dishIds 菜品id，逗号分隔，如 ?dishIds=47,77
     * @return 点赞状态列表
     */
    @GetMapping("/status")
    @ApiOperation("批量查询菜品点赞状态")
    public Result<List<DishLikeVO>> listStatus(@RequestParam("dishIds") List<Long> dishIds) {
        return Result.success(dishLikeService.listStatus(dishIds));
    }
}
