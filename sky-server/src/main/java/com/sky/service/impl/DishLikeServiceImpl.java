package com.sky.service.impl;

import com.sky.constant.MessageConstant;
import com.sky.constant.RedisConstant;
import com.sky.context.BaseContext;
import com.sky.entity.Dish;
import com.sky.exception.BaseException;
import com.sky.mapper.DishMapper;
import com.sky.service.DishLikeService;
import com.sky.vo.DishLikeVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 菜品点赞
 * <p>
 * 数据全放在 Redis 的 Set 里（Key = dish:liked:{菜品id}，成员 = userId）：
 * - 点赞就是 SADD、取消就是 SREM，重复执行结果一样，**天然幂等**，不用先查再判断
 * - 点赞数直接 SCARD，不用自己维护计数器（也就不会出现计数器和明细对不上的经典问题）
 * - 判断某人点没点过用 SISMEMBER
 * <p>
 * 一个菜品一个 Key，不会出现热 Key 写冲突的问题；真要拆分也只需要按菜品再分片
 * <p>
 * Step20 起还多写一份：每次"真的点赞/真的取消"都往 ZSet `dish:like:log` 记一条流水
 * （member = 菜品id:用户id，score = 时间戳），人气排行榜就是从这份流水里按时间窗口聚合出来的
 */
@Service
@Slf4j
public class DishLikeServiceImpl implements DishLikeService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private DishMapper dishMapper;

    /**
     * 给菜品点赞
     *
     * @param dishId 菜品id
     * @return 点赞之后的最新状态
     */
    @Override
    public DishLikeVO like(Long dishId) {
        Dish dish = checkDish(dishId);
        Long userId = currentUserId();
        String key = RedisConstant.DISH_LIKED_PREFIX + dishId;

        //SADD 加的是 Set 成员，同一个人点第二遍只是把同一个成员又写了一次，数量不会变。
        //但返回值能告诉我们"这次到底是不是新加的"——只有新加才记流水，见下面
        Long added = stringRedisTemplate.opsForSet().add(key, String.valueOf(userId));
        if (added != null && added > 0) {
            //记一条点赞流水（人气榜的数据来源）。
            //⚠️ 重复点赞不能刷新时间戳：流水的时间戳是"今日榜/近7天榜"的依据，
            //   老赞被刷新成今天，就会凭空出现在日榜里
            stringRedisTemplate.opsForZSet().add(RedisConstant.DISH_LIKE_LOG_KEY,
                    likeLogMember(dishId, userId), System.currentTimeMillis());
        }
        return buildVO(dish);
    }

    /**
     * 取消点赞
     *
     * @param dishId 菜品id
     * @return 取消之后的最新状态
     */
    @Override
    public DishLikeVO unlike(Long dishId) {
        Dish dish = checkDish(dishId);
        Long userId = currentUserId();
        String key = RedisConstant.DISH_LIKED_PREFIX + dishId;

        //SREM 删一个本来就不在的成员，也只是返回 0，同样不会出错
        Long removed = stringRedisTemplate.opsForSet().remove(key, String.valueOf(userId));
        if (removed != null && removed > 0) {
            //确实取消了才删流水：没取消过就删，会把别人（或自己更早）的那条记录误删
            stringRedisTemplate.opsForZSet().remove(RedisConstant.DISH_LIKE_LOG_KEY,
                    likeLogMember(dishId, userId));
        }
        return buildVO(dish);
    }

    /**
     * 查询当前用户对某道菜的点赞状态
     *
     * @param dishId 菜品id
     * @return 当前状态
     */
    @Override
    public DishLikeVO status(Long dishId) {
        return buildVO(checkDish(dishId));
    }

    /**
     * 批量查询点赞状态
     *
     * @param dishIds 菜品id集合
     * @return 与入参顺序一致的点赞状态列表
     */
    @Override
    public List<DishLikeVO> listStatus(List<Long> dishIds) {
        if (dishIds == null || dishIds.isEmpty()) {
            return new ArrayList<>();
        }
        //一次把菜品查出来，别在循环里逐条查库
        Map<Long, Dish> dishMap = dishMapper.selectBatchIds(dishIds).stream()
                .collect(Collectors.toMap(Dish::getId, Function.identity()));

        List<DishLikeVO> result = new ArrayList<>(dishIds.size());
        for (Long dishId : dishIds) {
            Dish dish = dishMap.get(dishId);
            if (dish == null) {
                //菜品被删了，这一项直接跳过，前端按 dishId 匹配不上就不显示状态
                continue;
            }
            //每道菜 2 次 Redis 往返（SCARD + SISMEMBER）。菜单规模（几十道）下完全可以接受，
            //真要再快就得用 pipeline / Lua 一次把整批读回来，那是另一个量级的优化，先不做
            result.add(buildVO(dish));
        }
        return result;
    }

    /**
     * 查菜品，不存在就直接挡掉：不然会往 Redis 里写下一堆指向不存在菜品的 Key
     */
    private Dish checkDish(Long dishId) {
        if (dishId == null) {
            throw new BaseException(MessageConstant.DISH_NOT_FOUND);
        }
        Dish dish = dishMapper.selectById(dishId);
        if (dish == null) {
            throw new BaseException(MessageConstant.DISH_NOT_FOUND);
        }
        return dish;
    }

    private Long currentUserId() {
        return BaseContext.getCurrentId();
    }

    /**
     * 点赞流水的成员格式：{菜品id}:{用户id}
     * <p>
     * 一道菜 + 一个人 = 一条唯一记录，正好符合"一个人对一道菜只算一次赞"的业务含义
     */
    private String likeLogMember(Long dishId, Long userId) {
        return dishId + ":" + userId;
    }

    /**
     * 组装返回结果，状态一律以 Redis 里的实际值为准
     * <p>
     * 故意不把「我刚加了/刚删了」当成结论：多查这一次，返回给前端的就是真实状态，
     * 也顺手验证了幂等到底有没有生效
     */
    private DishLikeVO buildVO(Dish dish) {
        String key = RedisConstant.DISH_LIKED_PREFIX + dish.getId();
        Long likeCount = stringRedisTemplate.opsForSet().size(key);
        Boolean liked = stringRedisTemplate.opsForSet()
                .isMember(key, String.valueOf(currentUserId()));
        return DishLikeVO.builder()
                .dishId(dish.getId())
                .dishName(dish.getName())
                .dishImage(dish.getImage())
                .liked(Boolean.TRUE.equals(liked))
                .likeCount(likeCount == null ? 0 : likeCount.intValue())
                .build();
    }
}
