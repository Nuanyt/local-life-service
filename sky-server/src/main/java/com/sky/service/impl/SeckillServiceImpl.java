package com.sky.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.sky.constant.MessageConstant;
import com.sky.constant.RedisConstant;
import com.sky.constant.SeckillConstant;
import com.sky.context.BaseContext;
import com.sky.dto.SeckillActivityDTO;
import com.sky.dto.SeckillDishDTO;
import com.sky.dto.SeckillOrderDTO;
import com.sky.dto.SeckillPageQueryDTO;
import com.sky.entity.AddressBook;
import com.sky.entity.Dish;
import com.sky.entity.OrderDetail;
import com.sky.entity.Orders;
import com.sky.entity.SeckillActivity;
import com.sky.entity.SeckillDish;
import com.sky.exception.OrderBusinessException;
import com.sky.exception.SeckillBusinessException;
import com.sky.mapper.AddressBookMapper;
import com.sky.mapper.DishMapper;
import com.sky.mapper.OrderDetailMapper;
import com.sky.mapper.OrderMapper;
import com.sky.mapper.SeckillActivityMapper;
import com.sky.mapper.SeckillDishMapper;
import com.sky.result.PageResult;
import com.sky.service.SeckillService;
import com.sky.vo.SeckillActivityVO;
import com.sky.vo.SeckillDishVO;
import com.sky.vo.SeckillOrderVO;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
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
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private OrderDetailMapper orderDetailMapper;
    @Autowired
    private AddressBookMapper addressBookMapper;
    @Autowired
    private RedissonClient redissonClient;
    @Autowired
    private TransactionTemplate transactionTemplate;

    /**
     * 秒杀脚本：判断活动时间、判断库存、判断是否已下单、扣减库存、记录下单用户，
     * 五步在 Lua 里原子完成，避免并发下的超卖与一人多单
     * <p>
     * 启动时读一次，之后复用同一个对象（Redis 会缓存脚本，后续只传 SHA1）
     */
    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;

    static {
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(new ClassPathResource("lua/seckill.lua"));
        SECKILL_SCRIPT.setResultType(Long.class);
    }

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

    /**
     * 用户端：秒杀下单
     * <p>
     * 防并发一共两层：
     * 1、Lua 脚本是主力——判断活动时间、判断库存、判断是否已下单、扣减库存、记录下单用户，
     * 五步原子完成，把绝大多数并发请求挡在 Redis 里，根本不碰数据库
     * 2、Redisson 分布式锁做兜底——把「跑脚本 + 订单落库」这段串起来。
     * 为什么要锁：脚本放行之后、订单落库之前有一段窗口，同一用户并发打进来可能出现
     * 两个线程都以为自己是第一个，最后多落一条订单；而且落库失败要回补 Redis 库存，
     * 并发下这个回补动作也需要被串起来
     * <p>
     * 锁的粒度是「活动 + 菜品 + 用户」：只有同一个用户抢同一道菜才会排队，不同用户互不影响。
     * 这里用 Redisson 而不是 synchronized：本地锁只能锁住单个 JVM，服务一扩成多实例就失效了
     * （自研的 Redis 锁写法见 {@code SimpleRedisLock}，作为演进对照保留）
     *
     * @param seckillOrderDTO
     * @return
     */
    @Override
    public SeckillOrderVO seckillOrder(SeckillOrderDTO seckillOrderDTO) {
        Long userId = BaseContext.getCurrentId();
        Long activityId = seckillOrderDTO.getActivityId();
        Long dishId = seckillOrderDTO.getDishId();

        //1、基础校验，把明显不合法的情况先挡掉，省得白跑一次脚本
        if (activityId == null || dishId == null) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_DISH_NOT_IN_ACTIVITY);
        }
        SeckillActivity activity = seckillActivityMapper.selectById(activityId);
        if (activity == null) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_ACTIVITY_NOT_FOUND);
        }
        if (!SeckillConstant.ACTIVITY_PUBLISHED.equals(activity.getStatus())) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_NOT_PUBLISHED);
        }
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(activity.getBeginTime()) || now.isAfter(activity.getEndTime())) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_PERIOD_ERROR);
        }

        SeckillDish seckillDish = seckillDishMapper.selectOne(new LambdaQueryWrapper<SeckillDish>()
                .eq(SeckillDish::getActivityId, activityId)
                .eq(SeckillDish::getDishId, dishId));
        if (seckillDish == null) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_DISH_NOT_IN_ACTIVITY);
        }

        //2、秒杀订单直接用默认收货地址，前端不用再选一次
        List<AddressBook> addressBooks = addressBookMapper.list(AddressBook.builder()
                .userId(userId)
                .isDefault(1)
                .build());
        if (addressBooks == null || addressBooks.isEmpty()) {
            throw new OrderBusinessException(MessageConstant.ADDRESS_BOOK_IS_NULL);
        }
        AddressBook addressBook = addressBooks.get(0);

        //3、加分布式锁，锁住「跑脚本 + 落库」这一段
        String lockKey = RedisConstant.LOCK_SECKILL_PREFIX + activityId + ":" + dishId + ":" + userId;
        RLock lock = redissonClient.getLock(lockKey);
        boolean locked;
        try {
            //最多等 2 秒，拿到之后最多持有 10 秒；业务跑完会主动释放，10 秒只是兜底
            locked = lock.tryLock(SeckillConstant.LOCK_WAIT_SECONDS,
                    SeckillConstant.LOCK_LEASE_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SeckillBusinessException(MessageConstant.SECKILL_LOCK_BUSY);
        }
        if (!locked) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_LOCK_BUSY);
        }

        try {
            //4、跑脚本：库存、一人一单、扣减、记录，一次原子执行完
            String stockKey = RedisConstant.SECKILL_STOCK_PREFIX + activityId;
            String orderKey = RedisConstant.SECKILL_ORDER_PREFIX + activityId + ":" + dishId;
            Long result = stringRedisTemplate.execute(SECKILL_SCRIPT,
                    Arrays.asList(stockKey, orderKey),
                    String.valueOf(dishId),
                    String.valueOf(userId),
                    String.valueOf(activity.getEndTime().atZone(ZoneId.systemDefault()).toEpochSecond()),
                    //当前时间由这里传进去：脚本里不能用 TIME（非确定性命令之后不能执行写命令）
                    String.valueOf(Instant.now().getEpochSecond()));

            //5、按脚本返回码给出对应提示。这里直接往外抛，不会走到下面的库存补偿
            if (result == null) {
                throw new SeckillBusinessException(MessageConstant.SECKILL_ORDER_FAILED);
            }
            if (result.equals(1L)) {
                throw new SeckillBusinessException(MessageConstant.SECKILL_OUT_OF_STOCK);
            }
            if (result.equals(2L)) {
                throw new SeckillBusinessException(MessageConstant.SECKILL_ALREADY_ORDERED);
            }
            if (result.equals(3L)) {
                throw new SeckillBusinessException(MessageConstant.SECKILL_NOT_PUBLISHED);
            }
            if (result.equals(4L)) {
                throw new SeckillBusinessException(MessageConstant.SECKILL_PERIOD_ERROR);
            }

            //6、库存已经扣掉了，接着落库。
            //   事务用编程式显式包住，是为了让「释放锁」发生在「事务提交」之后——
            //   如果锁在事务里释放，会出现锁已经放了、事务还没提交，别人拿到锁读到旧数据的窗口
            try {
                return transactionTemplate.execute(status ->
                        createSeckillOrder(userId, activity, seckillDish, addressBook));
            } catch (Exception e) {
                //落库失败要把 Redis 里的库存和用户标记还回去，
                //否则这份库存就白扣了，用户重新抢还会被判定成「已经下过单」
                stringRedisTemplate.opsForHash().increment(stockKey, String.valueOf(dishId), 1);
                stringRedisTemplate.opsForSet().remove(orderKey, String.valueOf(userId));
                log.error("秒杀订单落库失败，已把Redis库存还回去。userId：{}，活动：{}，菜品：{}",
                        userId, activityId, dishId, e);
                throw new SeckillBusinessException(MessageConstant.SECKILL_ORDER_FAILED);
            }
        } finally {
            //只释放自己加的锁，避免把别人的锁解掉
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 创建秒杀订单
     * <p>
     * 订单里记下活动id（超时未支付时靠它回补库存），明细里存的是秒杀价，一个人只买一份
     *
     * @param userId      用户id
     * @param activity    活动
     * @param seckillDish 活动菜品
     * @param addressBook 默认收货地址
     * @return
     */
    private SeckillOrderVO createSeckillOrder(Long userId, SeckillActivity activity,
                                              SeckillDish seckillDish, AddressBook addressBook) {
        Dish dish = dishMapper.selectById(seckillDish.getDishId());
        if (dish == null) {
            throw new SeckillBusinessException(MessageConstant.SECKILL_DISH_NOT_IN_ACTIVITY);
        }

        Orders orders = Orders.builder()
                .number(String.valueOf(System.currentTimeMillis()))
                .status(Orders.PENDING_PAYMENT)
                .userId(userId)
                .addressBookId(addressBook.getId())
                .orderTime(LocalDateTime.now())
                .payStatus(Orders.UN_PAID)
                .amount(seckillDish.getSeckillPrice())
                .remark("秒杀活动：" + activity.getName())
                .userName(addressBook.getConsignee())
                .phone(addressBook.getPhone())
                .address(addressBook.getProvinceName() + addressBook.getCityName()
                        + addressBook.getDistrictName() + addressBook.getDetail())
                .consignee(addressBook.getConsignee())
                .seckillActivityId(activity.getId())
                .build();
        orderMapper.insert(orders);

        OrderDetail orderDetail = OrderDetail.builder()
                .orderId(orders.getId())
                .dishId(dish.getId())
                .name(dish.getName())
                .image(dish.getImage())
                .number(1)
                .amount(seckillDish.getSeckillPrice())
                .build();
        orderDetailMapper.insert(orderDetail);

        //数据库里的已售数量同步 +1，后台统计能看到
        seckillDishMapper.update(null, new LambdaUpdateWrapper<SeckillDish>()
                .eq(SeckillDish::getId, seckillDish.getId())
                .setSql("sold = sold + 1"));

        log.info("用户{}秒杀成功，活动：{}，菜品：{}，订单号：{}",
                userId, activity.getId(), dish.getName(), orders.getNumber());

        return SeckillOrderVO.builder()
                .orderId(orders.getId())
                .orderNumber(orders.getNumber())
                .amount(seckillDish.getSeckillPrice())
                .build();
    }
}
