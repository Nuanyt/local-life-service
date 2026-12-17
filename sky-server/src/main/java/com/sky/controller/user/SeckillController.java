package com.sky.controller.user;

import com.sky.dto.SeckillOrderDTO;
import com.sky.result.Result;
import com.sky.service.SeckillService;
import com.sky.vo.SeckillActivityVO;
import com.sky.vo.SeckillOrderVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 用户端秒杀活动
 */
@RestController("userSeckillController")
@RequestMapping("/user/seckill")
@Api(tags = "用户端秒杀接口")
@Slf4j
public class SeckillController {

    @Autowired
    private SeckillService seckillService;

    /**
     * 可参与的秒杀活动
     *
     * @return
     */
    @GetMapping("/list")
    @ApiOperation("查询可参与的秒杀活动")
    public Result<List<SeckillActivityVO>> list() {
        List<SeckillActivityVO> list = seckillService.listAvailable();
        return Result.success(list);
    }

    /**
     * 活动详情
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    @ApiOperation("查询秒杀活动详情")
    public Result<SeckillActivityVO> detail(@PathVariable Long id) {
        SeckillActivityVO seckillActivityVO = seckillService.detail(id);
        return Result.success(seckillActivityVO);
    }

    /**
     * 秒杀下单
     * <p>
     * 库存扣减与一人一单校验在 Lua 脚本里原子完成，抢到之后直接生成一笔待付款订单
     *
     * @param seckillOrderDTO
     * @return
     */
    @PostMapping("/order")
    @ApiOperation("秒杀下单")
    public Result<SeckillOrderVO> seckillOrder(@RequestBody SeckillOrderDTO seckillOrderDTO) {
        log.info("用户秒杀下单：{}", seckillOrderDTO);
        SeckillOrderVO seckillOrderVO = seckillService.seckillOrder(seckillOrderDTO);
        return Result.success(seckillOrderVO);
    }
}
