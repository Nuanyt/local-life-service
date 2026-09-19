package com.sky.controller.admin;

import com.sky.dto.SeckillActivityDTO;
import com.sky.dto.SeckillPageQueryDTO;
import com.sky.result.PageResult;
import com.sky.result.Result;
import com.sky.service.SeckillService;
import com.sky.vo.SeckillActivityVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 秒杀活动管理
 */
@RestController
@RequestMapping("/admin/seckill")
@Api(tags = "秒杀活动管理接口")
@Slf4j
public class SeckillController {

    @Autowired
    private SeckillService seckillService;

    /**
     * 新增秒杀活动
     *
     * @param seckillActivityDTO
     * @return
     */
    @PostMapping
    @ApiOperation("新增秒杀活动")
    public Result save(@RequestBody SeckillActivityDTO seckillActivityDTO) {
        log.info("新增秒杀活动：{}", seckillActivityDTO);
        seckillService.save(seckillActivityDTO);
        return Result.success();
    }

    /**
     * 秒杀活动分页查询
     *
     * @param seckillPageQueryDTO
     * @return
     */
    @GetMapping("/page")
    @ApiOperation("秒杀活动分页查询")
    public Result<PageResult> page(SeckillPageQueryDTO seckillPageQueryDTO) {
        log.info("秒杀活动分页查询：{}", seckillPageQueryDTO);
        PageResult pageResult = seckillService.pageQuery(seckillPageQueryDTO);
        return Result.success(pageResult);
    }

    /**
     * 查询活动详情
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    @ApiOperation("查询秒杀活动详情")
    public Result<SeckillActivityVO> getById(@PathVariable Long id) {
        SeckillActivityVO seckillActivityVO = seckillService.getById(id);
        return Result.success(seckillActivityVO);
    }

    /**
     * 修改秒杀活动
     *
     * @param seckillActivityDTO
     * @return
     */
    @PutMapping
    @ApiOperation("修改秒杀活动")
    public Result update(@RequestBody SeckillActivityDTO seckillActivityDTO) {
        log.info("修改秒杀活动：{}", seckillActivityDTO);
        seckillService.update(seckillActivityDTO);
        return Result.success();
    }

    /**
     * 删除秒杀活动
     *
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    @ApiOperation("删除秒杀活动")
    public Result delete(@PathVariable Long id) {
        log.info("删除秒杀活动：{}", id);
        seckillService.delete(id);
        return Result.success();
    }

    /**
     * 发布活动并把库存预热到 Redis
     *
     * @param id
     * @return
     */
    @PostMapping("/publish/{id}")
    @ApiOperation("发布秒杀活动")
    public Result publish(@PathVariable Long id) {
        log.info("发布秒杀活动：{}", id);
        seckillService.publish(id);
        return Result.success();
    }
}
