package com.sky.controller.admin;

import com.sky.constant.DishRankConstant;
import com.sky.result.Result;
import com.sky.service.DishRankService;
import com.sky.vo.DishRankVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商家端的排行榜
 * <p>
 * 和 C 端共用同一套榜单数据和同一个 service：商家看「哪些菜卖得好、哪些菜有人气」，
 * 和用户看到的名次必须是一致的，所以两端读的是同一份 Redis 数据，
 * 只有「当前用户有没有点过赞」这一项管理端不回填（登录的是员工，不是用户）
 */
@RestController("adminDishRankController")
@RequestMapping("/admin/dishRank")
@Slf4j
@Api(tags = "B端-菜品排行榜接口")
public class DishRankController {

    @Autowired
    private DishRankService dishRankService;

    /**
     * 人气 / 销量排行榜
     *
     * @param type   榜单维度：hot 人气（默认）/ sales 销量
     * @param period 统计周期：day 今日（默认）/ week 近7天 / all 累计
     * @param limit  返回条数，默认 10，最大 50
     * @return 按分值倒序的榜单
     */
    @GetMapping("/list")
    @ApiOperation("人气/销量排行榜")
    public Result<List<DishRankVO>> list(
            @RequestParam(value = "type", defaultValue = DishRankConstant.TYPE_HOT) String type,
            @RequestParam(value = "period", defaultValue = DishRankConstant.PERIOD_DAY) String period,
            @RequestParam(value = "limit", required = false) Integer limit) {
        log.info("管理端查询排行榜：维度={}，周期={}，条数={}", type, period, limit);
        return Result.success(dishRankService.list(type, period, limit, false));
    }
}
