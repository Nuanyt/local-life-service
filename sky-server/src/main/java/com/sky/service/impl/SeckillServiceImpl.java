package com.sky.service.impl;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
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
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Range;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.lang.management.ManagementFactory;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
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
     * 消费线程，在 @PostConstruct 里启动
     */
    private SeckillOrderHandler orderHandler;

    /**
     * 本实例在消费组里的名字，用进程号拼，多实例部署时不至于重名
     */
    private static final String CONSUMER_NAME =
            "consumer-" + ManagementFactory.getRuntimeMXBean().getName().split("@")[0];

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
     * 用户端：秒杀下单（异步）
     * <p>
     * 三层处理，各管一段：
     * 1、Lua 脚本——判断活动时间、判断库存、判断是否已下单、扣减库存、记录下单用户，
     * 五步原子完成，把绝大多数并发请求挡在 Redis 里，根本不碰数据库
     * 2、Redisson 分布式锁——保证「跑脚本 + 投递消息」这段串行，
     * 防止同一个用户的并发请求把重复消息投进队列（多实例部署下本地锁做不到）
     * 3、Redis Stream + 后台线程——抢到之后，Lua 脚本顺手把订单消息 XADD 进 Stream 就返回，
     * 落库交给消费线程按消费组慢慢处理。接口的响应时间从「等落库」变成「只投递」
     * <p>
     * 为什么用 Stream 而不是内存队列：消息存在 Redis 里，服务重启不丢（启动时从 pending
     * 列表补处理），多实例也能共用同一个队列统一排队 —— 这是 Step15 内存队列做不到的
     *
     * @param seckillOrderDTO
     * @return 抢购结果。queued 为 true 表示已抢到、订单正在生成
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

        //3、加分布式锁，锁住「跑脚本 + 投递消息」这一段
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
            //4、先把订单消息组装好：订单号在这里定下来，用户拿着它就能查到订单，不用等落库完成
            SeckillOrderMessage message = buildMessage(userId, activity, seckillDish, dishId, addressBook);

            //5、跑脚本：判断活动是否结束、判断库存、判断一人一单、扣库存、记用户、投递消息，
            //   六步一次原子执行完。投递消息和扣库存绑在一起，不会出现「扣了库存却没订单」
            String stockKey = RedisConstant.SECKILL_STOCK_PREFIX + activityId;
            String orderKey = RedisConstant.SECKILL_ORDER_PREFIX + activityId + ":" + dishId;
            List<String> argv = new ArrayList<>();
            argv.add(String.valueOf(dishId));
            argv.add(String.valueOf(userId));
            argv.add(String.valueOf(activity.getEndTime().atZone(ZoneId.systemDefault()).toEpochSecond()));
            //当前时间由这里传进去：脚本里不能用 TIME（非确定性命令之后不能执行写命令）
            argv.add(String.valueOf(Instant.now().getEpochSecond()));
            //剩下的都是订单消息的 field/value，脚本按原顺序写进 Stream
            argv.addAll(toStreamFields(message));

            Long result = stringRedisTemplate.execute(SECKILL_SCRIPT,
                    Arrays.asList(stockKey, orderKey, RedisConstant.SECKILL_STREAM_KEY),
                    argv.toArray());

            //6、按脚本返回码给出对应提示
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

            //7、抢到了：消息已经在 Stream 里，直接返回订单号，落库交给消费线程
            return SeckillOrderVO.builder()
                    .orderNumber(message.getOrderNumber())
                    .amount(seckillDish.getSeckillPrice())
                    .queued(true)
                    .build();
        } finally {
            //只释放自己加的锁，避免把别人的锁解掉
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /* ==================== 超时未支付的库存回补 ==================== */

    /**
     * 处理支付超时的秒杀订单：取消订单并把占用的库存还回去
     * <p>
     * 为什么要单独做一个任务：普通订单（OrderTask）超时只改个状态就完事了，
     * 秒杀订单还额外占着 Redis 里的库存和「已下单」标记 —— 那两样不还回去，
     * 这份库存就永远卖不出去，用户也没法重新抢
     */
    @Override
    public int cancelTimeoutOrder() {
        //1、找出超时未支付的秒杀订单：有活动id + 仍是待付款 + 下单已经超过 15 分钟
        LocalDateTime deadline = LocalDateTime.now().minusMinutes(SeckillConstant.ORDER_TIMEOUT_MINUTES);
        List<Orders> ordersList = orderMapper.selectList(new LambdaQueryWrapper<Orders>()
                .isNotNull(Orders::getSeckillActivityId)
                .eq(Orders::getStatus, Orders.PENDING_PAYMENT)
                .lt(Orders::getOrderTime, deadline));
        if (ordersList.isEmpty()) {
            return 0;
        }

        //2、要用的数据一次查齐，别在循环里一条一条查
        //   明细：秒杀一人一份，靠它拿 dishId
        List<Long> orderIds = ordersList.stream().map(Orders::getId).collect(Collectors.toList());
        Map<Long, Long> orderDishMap = orderDetailMapper.selectList(new LambdaQueryWrapper<OrderDetail>()
                        .in(OrderDetail::getOrderId, orderIds))
                .stream()
                .filter(detail -> detail.getDishId() != null)
                .collect(Collectors.toMap(OrderDetail::getOrderId, OrderDetail::getDishId, (a, b) -> a));

        //   seckill_dish：已售数量要按它的主键更新，「活动id:菜品id」正好能唯一定位一条
        List<Long> activityIds = ordersList.stream().map(Orders::getSeckillActivityId)
                .distinct().collect(Collectors.toList());
        Map<String, Long> seckillDishMap = seckillDishMapper.selectList(
                        new LambdaQueryWrapper<SeckillDish>().in(SeckillDish::getActivityId, activityIds))
                .stream()
                .collect(Collectors.toMap(
                        seckillDish -> seckillDish.getActivityId() + ":" + seckillDish.getDishId(),
                        SeckillDish::getId));

        //3、逐单处理，一单出错不影响其它单
        int count = 0;
        for (Orders order : ordersList) {
            Long dishId = orderDishMap.get(order.getId());
            if (dishId == null) {
                log.warn("秒杀超时订单{}查不到明细，跳过", order.getNumber());
                continue;
            }
            try {
                cancelTimeoutOrder(order, dishId,
                        seckillDishMap.get(order.getSeckillActivityId() + ":" + dishId));
                count++;
            } catch (Exception e) {
                //这一单没改成「已取消」，下一分钟的任务还会把它捞出来重试
                log.error("秒杀超时订单{}处理失败", order.getNumber(), e);
            }
        }
        log.info("支付超时的秒杀订单处理完成，共 {} 单，占用的库存已回补", count);
        return count;
    }

    /**
     * 取消一单超时未支付的秒杀订单，并把库存还回去
     * <p>
     * 顺序是先改库、后改 Redis：万一 Redis 那步失败，最多是这份库存少卖一份；
     * 反过来先还 Redis 再改库，一旦改库失败就变成「库存已经还了、订单却还存在」，
     * 多卖出去的那一份可没人兜底
     *
     * @param order          订单
     * @param dishId         订单里秒杀的那道菜
     * @param seckillDishId  seckill_dish 的主键，用来减已售数量
     */
    private void cancelTimeoutOrder(Orders order, Long dishId, Long seckillDishId) {
        //1、先取消订单。状态一改，下一次任务就捞不到它了，重复执行也不会重复回补
        order.setStatus(Orders.CANCELLED);
        order.setCancelReason(SeckillConstant.ORDER_TIMEOUT_CANCEL_REASON);
        order.setCancelTime(LocalDateTime.now());
        orderMapper.updateById(order);

        //2、库存加回去
        //   先确认库存 Key 还在：活动结束（或活动被删）之后这个 Key 会被 TTL 清掉，
        //   这时候再 HINCRBY 反而会凭空建出一个没有过期时间的脏 Key
        String stockKey = RedisConstant.SECKILL_STOCK_PREFIX + order.getSeckillActivityId();
        boolean stockAlive = Boolean.TRUE.equals(stringRedisTemplate.hasKey(stockKey));
        if (stockAlive) {
            stringRedisTemplate.opsForHash().increment(stockKey, String.valueOf(dishId), 1);

            //3、把用户从「已下单」集合里放出来，否则他重新抢会被判成已经抢过
            stringRedisTemplate.opsForSet().remove(
                    RedisConstant.SECKILL_ORDER_PREFIX + order.getSeckillActivityId() + ":" + dishId,
                    String.valueOf(order.getUserId()));
        }

        //4、数据库里的已售数量也减回去，后台统计的口径才是对的
        if (seckillDishId != null) {
            seckillDishMapper.update(null, new LambdaUpdateWrapper<SeckillDish>()
                    .eq(SeckillDish::getId, seckillDishId)
                    .gt(SeckillDish::getSold, 0)
                    .setSql("sold = sold - 1"));
        }
        log.info("秒杀订单{}超时未支付，已取消并回补库存。活动：{}，菜品：{}",
                order.getNumber(), order.getSeckillActivityId(), dishId);
    }

    /* ==================== 异步落库 ==================== */

    /**
     * 秒杀下单消息的 field 名，组装与解析两边共用，避免写错字符串
     */
    private static final String FIELD_USER_ID = "userId";
    private static final String FIELD_ACTIVITY_ID = "activityId";
    private static final String FIELD_ACTIVITY_NAME = "activityName";
    private static final String FIELD_SECKILL_DISH_ID = "seckillDishId";
    private static final String FIELD_DISH_ID = "dishId";
    private static final String FIELD_SECKILL_PRICE = "seckillPrice";
    private static final String FIELD_ADDRESS_ID = "addressBookId";
    private static final String FIELD_CONSIGNEE = "consignee";
    private static final String FIELD_PHONE = "phone";
    private static final String FIELD_ADDRESS = "address";
    private static final String FIELD_ORDER_NUMBER = "orderNumber";

    /**
     * 应用启动时：建好消费组 → 补处理上次没落库的消息 → 拉起消费线程
     */
    @PostConstruct
    public void startOrderHandler() {
        createStreamGroup();
        recoverPendingMessages();
        orderHandler = new SeckillOrderHandler();
        orderHandler.start();
        log.info("秒杀订单消费线程已启动，消费组：{}，消费者：{}",
                SeckillConstant.ORDER_STREAM_GROUP, CONSUMER_NAME);
    }

    /**
     * 创建消费组
     * <p>
     * MKSTREAM 的意思是「流不存在就顺手建一个」，省得第一次下单时因为没有消费者而报错。
     * 组已经存在（服务重启）时会报错，忽略即可
     */
    private void createStreamGroup() {
        try {
            stringRedisTemplate.execute((RedisCallback<Object>) connection -> {
                connection.streamCommands().xGroupCreate(
                        RedisConstant.SECKILL_STREAM_KEY.getBytes(StandardCharsets.UTF_8),
                        SeckillConstant.ORDER_STREAM_GROUP, ReadOffset.latest(), true);
                return null;
            });
        } catch (Exception e) {
            //绝大多数情况是消费组已经存在（服务重启），直接复用即可
            log.info("秒杀消费组已存在，直接复用：{}", SeckillConstant.ORDER_STREAM_GROUP);
        }
    }

    /**
     * 补处理「已投递但未确认」的消息
     * <p>
     * 上次服务挂掉时，可能有一批消息已经被消费线程取走，还没来得及落库（或落库了还没 ACK）。
     * 这些消息一直挂在 pending 列表里，重启后如果不处理就真的丢单了。
     * 这里在启动阶段先把它们捞出来重新落库，再统一 ACK 掉
     */
    private void recoverPendingMessages() {
        //按消费组维度查 pending，不管当初是分给哪个消费者的
        PendingMessages pending = stringRedisTemplate.opsForStream().pending(
                RedisConstant.SECKILL_STREAM_KEY, SeckillConstant.ORDER_STREAM_GROUP,
                Range.closed("-", "+"), SeckillConstant.ORDER_PENDING_MAX);
        if (pending == null || pending.isEmpty()) {
            return;
        }

        List<SeckillOrderMessage> messages = new ArrayList<>();
        List<RecordId> ids = new ArrayList<>();
        for (PendingMessage pendingMessage : pending) {
            RecordId id = pendingMessage.getId();
            //用消息的 ID 把它从流里原样读出来
            List<MapRecord<String, Object, Object>> records = stringRedisTemplate.opsForStream()
                    .range(RedisConstant.SECKILL_STREAM_KEY, Range.closed(id.getValue(), id.getValue()));
            if (records != null && !records.isEmpty()) {
                messages.add(toMessage(records.get(0).getValue()));
            }
            //读不到的（比如被 MAXLEN 裁掉了）也一并确认掉，别让它永远留在 pending 里
            ids.add(id);
        }

        log.info("启动补偿：发现 {} 条未确认的秒杀订单消息", messages.size());
        for (int i = 0; i < messages.size(); i += SeckillConstant.ORDER_BATCH_SIZE) {
            saveOrderBatch(messages.subList(i,
                    Math.min(i + SeckillConstant.ORDER_BATCH_SIZE, messages.size())));
        }
        stringRedisTemplate.opsForStream().acknowledge(RedisConstant.SECKILL_STREAM_KEY,
                SeckillConstant.ORDER_STREAM_GROUP, ids.toArray(new RecordId[0]));
    }

    /**
     * 应用关闭时让消费线程退出
     * <p>
     * 已经投递进 Stream 但还没落库的消息不会丢：它们会留在 pending 列表里，
     * 下次启动时由 recoverPendingMessages() 补上
     */
    @PreDestroy
    public void stopOrderHandler() {
        if (orderHandler != null) {
            orderHandler.interrupt();
        }
    }

    /**
     * 组装待投递的订单消息
     * <p>
     * 落库要用到的信息都在这儿带齐了，消费线程不用再回头查活动和地址
     */
    private SeckillOrderMessage buildMessage(Long userId, SeckillActivity activity,
                                             SeckillDish seckillDish, Long dishId, AddressBook addressBook) {
        return SeckillOrderMessage.builder()
                .userId(userId)
                .activityId(activity.getId())
                .activityName(activity.getName())
                .seckillDishId(seckillDish.getId())
                .dishId(dishId)
                .seckillPrice(seckillDish.getSeckillPrice())
                .addressBookId(addressBook.getId())
                .consignee(addressBook.getConsignee())
                .phone(addressBook.getPhone())
                .address(str(addressBook.getProvinceName()) + str(addressBook.getCityName())
                        + str(addressBook.getDistrictName()) + str(addressBook.getDetail()))
                .orderNumber(IdWorker.getIdStr())
                .build();
    }

    /**
     * 把消息拍平成 Stream 的 field/value 列表，脚本里原样写进消息体
     */
    private List<String> toStreamFields(SeckillOrderMessage message) {
        List<String> fields = new ArrayList<>();
        fields.add(FIELD_USER_ID);
        fields.add(str(message.getUserId()));
        fields.add(FIELD_ACTIVITY_ID);
        fields.add(str(message.getActivityId()));
        fields.add(FIELD_ACTIVITY_NAME);
        fields.add(str(message.getActivityName()));
        fields.add(FIELD_SECKILL_DISH_ID);
        fields.add(str(message.getSeckillDishId()));
        fields.add(FIELD_DISH_ID);
        fields.add(str(message.getDishId()));
        fields.add(FIELD_SECKILL_PRICE);
        fields.add(message.getSeckillPrice() == null ? "0" : message.getSeckillPrice().toPlainString());
        fields.add(FIELD_ADDRESS_ID);
        fields.add(str(message.getAddressBookId()));
        fields.add(FIELD_CONSIGNEE);
        fields.add(str(message.getConsignee()));
        fields.add(FIELD_PHONE);
        fields.add(str(message.getPhone()));
        fields.add(FIELD_ADDRESS);
        fields.add(str(message.getAddress()));
        fields.add(FIELD_ORDER_NUMBER);
        fields.add(str(message.getOrderNumber()));
        return fields;
    }

    /**
     * 从 Stream 的消息体还原成订单消息
     */
    private SeckillOrderMessage toMessage(Map<Object, Object> value) {
        return SeckillOrderMessage.builder()
                .userId(longValue(value, FIELD_USER_ID))
                .activityId(longValue(value, FIELD_ACTIVITY_ID))
                .activityName(str(value.get(FIELD_ACTIVITY_NAME)))
                .seckillDishId(longValue(value, FIELD_SECKILL_DISH_ID))
                .dishId(longValue(value, FIELD_DISH_ID))
                .seckillPrice(new BigDecimal(str(value.get(FIELD_SECKILL_PRICE))))
                .addressBookId(longValue(value, FIELD_ADDRESS_ID))
                .consignee(str(value.get(FIELD_CONSIGNEE)))
                .phone(str(value.get(FIELD_PHONE)))
                .address(str(value.get(FIELD_ADDRESS)))
                .orderNumber(str(value.get(FIELD_ORDER_NUMBER)))
                .build();
    }

    /**
     * 对象转字符串，null 转空串，避免拼出 "null" 这种地址
     */
    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /**
     * 取消息里的数字字段，取不到就返回 null
     */
    private static Long longValue(Map<Object, Object> value, String field) {
        Object v = value.get(field);
        return v == null ? null : Long.valueOf(v.toString());
    }

    /**
     * 待落库的秒杀订单消息
     * <p>
     * 落库要用到的信息都在这儿带齐了，消费线程不用再回头查活动和地址
     */
    @Data
    @Builder
    private static class SeckillOrderMessage {

        private Long userId;

        private Long activityId;

        private String activityName;

        /**
         * seckill_dish 的主键，用来累加数据库里的已售数量
         */
        private Long seckillDishId;

        private Long dishId;

        private BigDecimal seckillPrice;

        private Long addressBookId;

        private String consignee;

        private String phone;

        private String address;

        /**
         * 订单号，入队前就生成好
         */
        private String orderNumber;
    }

    /**
     * 秒杀订单落库的消费线程
     * <p>
     * 只用一个线程：落库的瓶颈在数据库，堆线程反而会把数据库压垮。
     * 单个线程 + 批量提交，已经把接口的响应时间从「等落库」降成了「只投递」
     */
    private class SeckillOrderHandler extends Thread {

        SeckillOrderHandler() {
            setName("seckill-order-handler");
            //设为守护线程，别拖着 JVM 不让退出
            setDaemon(true);
        }

        @Override
        public void run() {
            while (!isInterrupted()) {
                try {
                    //按消费组读消息：'>' 表示只取还没投递过的新消息，读过的不会重复给
                    List<MapRecord<String, Object, Object>> records = stringRedisTemplate.opsForStream()
                            .read(Consumer.from(SeckillConstant.ORDER_STREAM_GROUP, CONSUMER_NAME),
                                    StreamReadOptions.empty().count(SeckillConstant.ORDER_BATCH_SIZE),
                                    StreamOffset.create(RedisConstant.SECKILL_STREAM_KEY,
                                            ReadOffset.lastConsumed()));
                    if (records == null || records.isEmpty()) {
                        //暂时没消息，睡一会儿再读，不空转烧 CPU
                        Thread.sleep(SeckillConstant.ORDER_POLL_INTERVAL_MILLIS);
                        continue;
                    }

                    List<SeckillOrderMessage> batch = new ArrayList<>(records.size());
                    RecordId[] ids = new RecordId[records.size()];
                    for (int i = 0; i < records.size(); i++) {
                        batch.add(toMessage(records.get(i).getValue()));
                        ids[i] = records.get(i).getId();
                    }

                    saveOrderBatch(batch);
                    //落库完成就确认掉；失败的已经在 saveOrderBatch 里回补过 Redis 库存，
                    //再确认一次是为了不让它一直挂在 pending 列表里被反复补处理
                    stringRedisTemplate.opsForStream().acknowledge(RedisConstant.SECKILL_STREAM_KEY,
                            SeckillConstant.ORDER_STREAM_GROUP, ids);
                } catch (InterruptedException e) {
                    //停机时会走到这里：把中断标记还原，让循环条件自己跳出
                    Thread.currentThread().interrupt();
                    log.info("秒杀订单消费线程已退出");
                } catch (Exception e) {
                    //单批失败已经在 saveOrderBatch 里兜住了，这里只是防止线程被意外异常干掉
                    log.error("秒杀订单消费线程出现异常", e);
                }
            }
        }
    }

    /**
     * 一批消息落库
     * <p>
     * 整批放在一个事务里：订单要逐条 insert（明细里得用自增出来的订单id），
     * 明细用现成的批量插入，一批一次提交，比一条一个事务省很多数据库往返。
     * 只要有一条失败，整批回滚，并把这一批的库存全部还回 Redis
     *
     * @param batch 一批消息
     */
    private void saveOrderBatch(List<SeckillOrderMessage> batch) {
        //菜品信息批量查一次，别在循环里一条一条查
        List<Long> dishIds = batch.stream()
                .map(SeckillOrderMessage::getDishId)
                .distinct()
                .collect(Collectors.toList());
        Map<Long, Dish> dishMap = dishMapper.selectBatchIds(dishIds).stream()
                .collect(Collectors.toMap(Dish::getId, dish -> dish));

        try {
            transactionTemplate.executeWithoutResult(status -> {
                List<OrderDetail> details = new ArrayList<>(batch.size());
                for (SeckillOrderMessage message : batch) {
                    Orders orders = buildOrders(message);
                    orderMapper.insert(orders);
                    details.add(buildOrderDetail(orders.getId(), message, dishMap.get(message.getDishId())));
                }
                orderDetailMapper.insertBatch(details);
                increaseSold(batch);
            });
            log.info("秒杀订单落库成功，本批 {} 单", batch.size());
        } catch (Exception e) {
            log.error("秒杀订单落库失败，本批 {} 单已回补 Redis 库存", batch.size(), e);
            batch.forEach(this::rollbackRedis);
        }
    }

    /**
     * 组装订单
     *
     * @param message 消息
     * @return 订单实体
     */
    private Orders buildOrders(SeckillOrderMessage message) {
        return Orders.builder()
                .number(message.getOrderNumber())
                .status(Orders.PENDING_PAYMENT)
                .userId(message.getUserId())
                .addressBookId(message.getAddressBookId())
                .orderTime(LocalDateTime.now())
                .payStatus(Orders.UN_PAID)
                .amount(message.getSeckillPrice())
                .remark("秒杀活动：" + message.getActivityName())
                .userName(message.getConsignee())
                .phone(message.getPhone())
                .address(message.getAddress())
                .consignee(message.getConsignee())
                .seckillActivityId(message.getActivityId())
                .build();
    }

    /**
     * 组装订单明细，一个人只买一份
     *
     * @param orderId 订单id
     * @param message 消息
     * @param dish    菜品，理论上查得到；查不到就留空，不能让一条明细把整批拖垮
     * @return 订单明细
     */
    private OrderDetail buildOrderDetail(Long orderId, SeckillOrderMessage message, Dish dish) {
        return OrderDetail.builder()
                .orderId(orderId)
                .dishId(message.getDishId())
                .name(dish == null ? "" : dish.getName())
                .image(dish == null ? null : dish.getImage())
                .number(1)
                .amount(message.getSeckillPrice())
                .build();
    }

    /**
     * 数据库里的已售数量同步累加，后台统计能看到
     *
     * @param batch 一批消息
     */
    private void increaseSold(List<SeckillOrderMessage> batch) {
        Map<Long, Long> soldMap = batch.stream().collect(
                Collectors.groupingBy(SeckillOrderMessage::getSeckillDishId, Collectors.counting()));
        soldMap.forEach((seckillDishId, count) -> seckillDishMapper.update(null,
                new LambdaUpdateWrapper<SeckillDish>()
                        .eq(SeckillDish::getId, seckillDishId)
                        .setSql("sold = sold + " + count)));
    }

    /**
     * 落库失败时把 Redis 里的库存和下单标记还回去
     * <p>
     * 不还的话这份库存就白扣了，用户重新抢还会被判成「已经下过单」
     *
     * @param message 消息
     */
    private void rollbackRedis(SeckillOrderMessage message) {
        stringRedisTemplate.opsForHash().increment(
                RedisConstant.SECKILL_STOCK_PREFIX + message.getActivityId(),
                String.valueOf(message.getDishId()), 1);
        stringRedisTemplate.opsForSet().remove(
                RedisConstant.SECKILL_ORDER_PREFIX + message.getActivityId() + ":" + message.getDishId(),
                String.valueOf(message.getUserId()));
    }
}
