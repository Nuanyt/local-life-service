package com.sky.controller.user;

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

@RestController("userDishRankController")
@RequestMapping("/user/dishRank")
@Slf4j
@Api(tags = "C端-菜品排行榜接口")
public class DishRankController {

    @Autowired
    private DishRankService dishRankService;

    /**
     * 人气 / 销量排行榜
     *
     * @param type  榜单维度：hot 人气（默认）/ sales 销量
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
        log.info("查询排行榜：维度={}，周期={}，条数={}", type, period, limit);
        //用户端要回填「自己赞没赞过」，方便列表里直接显示 ♥
        return Result.success(dishRankService.list(type, period, limit, true));
    }
}
