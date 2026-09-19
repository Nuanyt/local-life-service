package com.sky.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.sky.constant.MessageConstant;
import com.sky.constant.RedisConstant;
import com.sky.constant.SeckillConstant;
import com.sky.dto.SeckillActivityDTO;
import com.sky.dto.SeckillDishDTO;
import com.sky.dto.SeckillPageQueryDTO;
import com.sky.entity.Dish;
import com.sky.entity.SeckillActivity;
import com.sky.entity.SeckillDish;
import com.sky.exception.SeckillBusinessException;
import com.sky.mapper.DishMapper;
import com.sky.mapper.SeckillActivityMapper;
import com.sky.mapper.SeckillDishMapper;
import com.sky.result.PageResult;
import com.sky.service.SeckillService;
import com.sky.vo.SeckillActivityVO;
import com.sky.vo.SeckillDishVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
public class SeckillServiceImpl implements SeckillService {

    @Autowired
    private SeckillActivityMapper seckillActivityMapper;
    @Autowired
    private SeckillDishMapper seckillDishMapper;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 新增秒杀活动
     *
     * @param seckillActivityDTO
     */
    @Override
    @Transactional
    public void save(SeckillActivityDTO seckillActivityDTO) {
        checkTime(seckillActivityDTO);
        checkDishes(seckillActivityDTO);

        SeckillActivity activity = new SeckillActivity();
        BeanUtils.copyProperties(seckillActivityDTO, activity);
        //新建的活动一律是未发布状态，等确认无误后再发布并预热库存
        activity.setStatus(SeckillConstant.ACTIVITY_NOT_PUBLISHED);
        seckillActivityMapper.insert(activity);

        saveDishes(activity.getId(), seckillActivityDTO.getDishes());
        log.info("新增秒杀活动成功，id：{}，菜品数：{}", activity.getId(), seckillActivityDTO.getDishes().size());
    }

    /**
     * 秒杀活动分页查询
     *
     * @param seckillPageQueryDTO
     * @return
     */
    @Override
    public PageResult pageQuery(SeckillPageQueryDTO seckillPageQueryDTO) {
        PageHelper.startPage(seckillPageQueryDTO.getPage(), seckillPageQueryDTO.getPageSize());
        Page<SeckillActivity> page = seckillActivityMapper.pageQuery(seckillPageQueryDTO);
        return new PageResult(page.getTotal(), page.getResult());
    }

    /**
     * 查询活动详情
     *
     * @param id
     * @return
     */
    @Override
    public SeckillActivityVO getById(Long id) {
        SeckillActivity activity = seckillActivityMapper.selectById(id);
        if (activity == null) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_ACTIVITY_NOT_FOUND);
        }
        return buildActivityVO(activity, LocalDateTime.now());
    }

    /**
     * 修改秒杀活动
     * <p>
     * 已发布的活动不允许修改：它的库存已经预热进 Redis，改了菜品或库存会和 Redis 里的数据对不上
     *
     * @param seckillActivityDTO
     */
    @Override
    @Transactional
    public void update(SeckillActivityDTO seckillActivityDTO) {
        checkTime(seckillActivityDTO);
        checkDishes(seckillActivityDTO);

        SeckillActivity activity = seckillActivityMapper.selectById(seckillActivityDTO.getId());
        if (activity == null) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_ACTIVITY_NOT_FOUND);
        }
        if (SeckillConstant.ACTIVITY_PUBLISHED.equals(activity.getStatus())) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_ALREADY_PUBLISHED);
        }

        SeckillActivity update = new SeckillActivity();
        BeanUtils.copyProperties(seckillActivityDTO, update);
        seckillActivityMapper.updateById(update);

        //菜品明细整体重建，先删后插，避免逐条比对的复杂度
        seckillDishMapper.delete(new LambdaQueryWrapper<SeckillDish>()
                .eq(SeckillDish::getActivityId, seckillActivityDTO.getId()));
        saveDishes(seckillActivityDTO.getId(), seckillActivityDTO.getDishes());
    }

    /**
     * 删除秒杀活动
     *
     * @param id
     */
    @Override
    @Transactional
    public void delete(Long id) {
        SeckillActivity activity = seckillActivityMapper.selectById(id);
        if (activity == null) {
            //已经不存在就当作删除成功，保证重复调用不出错
            return;
        }
        if (SeckillConstant.ACTIVITY_PUBLISHED.equals(activity.getStatus())) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_ACTIVITY_ON_SALE);
        }

        seckillDishMapper.delete(new LambdaQueryWrapper<SeckillDish>()
                .eq(SeckillDish::getActivityId, id));
        seckillActivityMapper.deleteById(id);
    }

    /**
     * 发布活动并把库存预热到 Redis
     * <p>
     * 库存用 Hash 保存：Key 是 seckill:stock:{活动id}，field 是菜品id，value 是剩余库存。
     * 这样 C 端展示剩余量、后续 Lua 扣减库存都只读这一个 Key
     *
     * @param id
     */
    @Override
    @Transactional
    public void publish(Long id) {
        SeckillActivity activity = seckillActivityMapper.selectById(id);
        if (activity == null) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_ACTIVITY_NOT_FOUND);
        }
        if (SeckillConstant.ACTIVITY_PUBLISHED.equals(activity.getStatus())) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_ALREADY_PUBLISHED);
        }

        LocalDateTime now = LocalDateTime.now();
        if (activity.getEndTime().isBefore(now)) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_ALREADY_ENDED);
        }

        //1、查出活动下的所有菜品
        List<SeckillDish> seckillDishes = seckillDishMapper.selectList(
                new LambdaQueryWrapper<SeckillDish>().eq(SeckillDish::getActivityId, id));

        //2、组装成 Hash 写入 Redis
        Map<String, String> stockMap = new HashMap<>();
        for (SeckillDish seckillDish : seckillDishes) {
            stockMap.put(String.valueOf(seckillDish.getDishId()),
                    String.valueOf(seckillDish.getSeckillStock()));
        }

        String stockKey = RedisConstant.SECKILL_STOCK_PREFIX + id;
        //先删掉可能残留的旧数据再整体写入，避免重复发布导致库存叠加
        stringRedisTemplate.delete(stockKey);
        stringRedisTemplate.opsForHash().putAll(stockKey, stockMap);
        //Key 活到活动结束，活动结束后自动清理
        stringRedisTemplate.expire(stockKey, Duration.between(now, activity.getEndTime()));

        //3、更新活动状态
        seckillActivityMapper.updateById(SeckillActivity.builder()
                .id(id)
                .status(SeckillConstant.ACTIVITY_PUBLISHED)
                .build());

        log.info("秒杀活动{}发布成功，库存已预热：{}", id, stockMap);
    }

    /**
     * 查询可秒杀的活动
     *
     * @return
     */
    @Override
    public List<SeckillActivityVO> listAvailable() {
        LocalDateTime now = LocalDateTime.now();
        //已发布且还没结束；未开始的也返回，页面上显示「即将开始」
        List<SeckillActivity> activities = seckillActivityMapper.selectList(
                new LambdaQueryWrapper<SeckillActivity>()
                        .eq(SeckillActivity::getStatus, SeckillConstant.ACTIVITY_PUBLISHED)
                        .ge(SeckillActivity::getEndTime, now)
                        .orderByAsc(SeckillActivity::getBeginTime));

        List<SeckillActivityVO> result = new ArrayList<>();
        for (SeckillActivity activity : activities) {
            result.add(buildActivityVO(activity, now));
        }
        return result;
    }

    /**
     * 查询活动详情
     *
     * @param id
     * @return
     */
    @Override
    public SeckillActivityVO detail(Long id) {
        SeckillActivity activity = seckillActivityMapper.selectById(id);
        if (activity == null) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_ACTIVITY_NOT_FOUND);
        }
        return buildActivityVO(activity, LocalDateTime.now());
    }

    /**
     * 组装活动返回结果：补上菜品信息、Redis 里的实时库存、运行状态
     *
     * @param activity 活动
     * @param now      当前时间
     * @return
     */
    private SeckillActivityVO buildActivityVO(SeckillActivity activity, LocalDateTime now) {
        List<SeckillDish> seckillDishes = seckillDishMapper.selectList(
                new LambdaQueryWrapper<SeckillDish>().eq(SeckillDish::getActivityId, activity.getId()));

        //一次查出用到的菜品，避免在循环里逐个查询
        Map<Long, Dish> dishMap = new HashMap<>();
        if (!seckillDishes.isEmpty()) {
            List<Long> dishIds = seckillDishes.stream()
                    .map(SeckillDish::getDishId)
                    .collect(Collectors.toList());
            dishMap = dishMapper.selectBatchIds(dishIds).stream()
                    .collect(Collectors.toMap(Dish::getId, Function.identity()));
        }

        //剩余库存以 Redis 为准
        Map<Object, Object> stockMap = stringRedisTemplate.opsForHash()
                .entries(RedisConstant.SECKILL_STOCK_PREFIX + activity.getId());

        List<SeckillDishVO> dishVOList = new ArrayList<>();
        for (SeckillDish seckillDish : seckillDishes) {
            Dish dish = dishMap.get(seckillDish.getDishId());
            if (dish == null) {
                //菜品被删掉了，这一项就不展示了
                continue;
            }
            Object stock = stockMap.get(String.valueOf(seckillDish.getDishId()));
            dishVOList.add(SeckillDishVO.builder()
                    .dishId(seckillDish.getDishId())
                    .dishName(dish.getName())
                    .dishImage(dish.getImage())
                    .originalPrice(dish.getPrice())
                    .seckillPrice(seckillDish.getSeckillPrice())
                    .seckillStock(seckillDish.getSeckillStock())
                    //还没预热时（未发布的活动）回退成「总量 - 已售」
                    .stock(stock == null
                            ? Math.max(seckillDish.getSeckillStock() - seckillDish.getSold(), 0)
                            : Integer.valueOf(stock.toString()))
                    .sold(seckillDish.getSold())
                    .build());
        }

        return SeckillActivityVO.builder()
                .id(activity.getId())
                .name(activity.getName())
                .beginTime(activity.getBeginTime())
                .endTime(activity.getEndTime())
                .status(activity.getStatus())
                .runningStatus(resolveRunningStatus(activity, now))
                .description(activity.getDescription())
                .dishes(dishVOList)
                .build();
    }

    /**
     * 按当前时间算出活动的运行状态
     *
     * @param activity 活动
     * @param now      当前时间
     * @return 0未开始 1进行中 2已结束
     */
    private Integer resolveRunningStatus(SeckillActivity activity, LocalDateTime now) {
        if (now.isBefore(activity.getBeginTime())) {
            return SeckillConstant.STATUS_NOT_STARTED;
        }
        if (now.isAfter(activity.getEndTime())) {
            return SeckillConstant.STATUS_ENDED;
        }
        return SeckillConstant.STATUS_RUNNING;
    }

    /**
     * 批量保存活动菜品
     *
     * @param activityId 活动id
     * @param dishes     菜品列表
     */
    private void saveDishes(Long activityId, List<SeckillDishDTO> dishes) {
        for (SeckillDishDTO dishDTO : dishes) {
            SeckillDish seckillDish = SeckillDish.builder()
                    .activityId(activityId)
                    .dishId(dishDTO.getDishId())
                    .seckillPrice(dishDTO.getSeckillPrice())
                    .seckillStock(dishDTO.getSeckillStock())
                    .sold(0)
                    .build();
            seckillDishMapper.insert(seckillDish);
        }
    }

    /**
     * 校验活动时间
     *
     * @param seckillActivityDTO
     */
    private void checkTime(SeckillActivityDTO seckillActivityDTO) {
        if (seckillActivityDTO.getBeginTime() == null || seckillActivityDTO.getEndTime() == null
                || !seckillActivityDTO.getEndTime().isAfter(seckillActivityDTO.getBeginTime())) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_TIME_ERROR);
        }
    }

    /**
     * 校验活动菜品
     *
     * @param seckillActivityDTO
     */
    private void checkDishes(SeckillActivityDTO seckillActivityDTO) {
        if (seckillActivityDTO.getDishes() == null || seckillActivityDTO.getDishes().isEmpty()) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_DISH_EMPTY);
        }
        for (SeckillDishDTO dishDTO : seckillActivityDTO.getDishes()) {
            if (dishDTO.getDishId() == null || dishDTO.getSeckillPrice() == null) {
                throw new SeckillBusinessException(MessageConstant.SECKILL_DISH_EMPTY);
            }
            if (dishDTO.getSeckillStock() == null || dishDTO.getSeckillStock() <= 0) {
                throw new SeckillBusinessException(MessageConstant.SECKILL_STOCK_INVALID);
            }
        }
    }
}
