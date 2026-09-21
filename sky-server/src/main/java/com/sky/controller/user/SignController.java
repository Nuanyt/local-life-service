package com.sky.controller.user;

import com.sky.entity.PointsGift;
import com.sky.entity.UserPoints;
import com.sky.result.Result;
import com.sky.service.SignService;
import com.sky.vo.SignVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户端每日签到与积分
 */
@RestController("userSignController")
@RequestMapping("/user/sign")
@Api(tags = "用户端签到与积分接口")
@Slf4j
public class SignController {

    @Autowired
    private SignService signService;

    /**
     * 每日签到
     */
    @PostMapping
    @ApiOperation("每日签到")
    public Result<SignVO> sign() {
        log.info("用户签到：{}", com.sky.context.BaseContext.getCurrentId());
        return Result.success(signService.sign());
    }

    /**
     * 签到状态
     */
    @GetMapping
    @ApiOperation("签到状态")
    public Result<SignVO> status() {
        return Result.success(signService.status());
    }

    /**
     * 可兑换奖励列表
     */
    @GetMapping("/gifts")
    @ApiOperation("可兑换奖励列表")
    public Result<List<PointsGift>> gifts() {
        return Result.success(signService.listGifts());
    }

    /**
     * 积分兑换
     */
    @PostMapping("/exchange/{giftId}")
    @ApiOperation("积分兑换奖励")
    public Result exchange(@PathVariable Long giftId) {
        log.info("用户兑换奖励：{}", giftId);
        signService.exchange(giftId);
        return Result.success();
    }

    /**
     * 我的积分流水
     */
    @GetMapping("/points")
    @ApiOperation("我的积分流水")
    public Result<List<UserPoints>> points() {
        return Result.success(signService.listPoints());
    }
}
