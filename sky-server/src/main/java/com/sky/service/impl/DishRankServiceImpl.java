package com.sky.service.impl;

import com.sky.constant.DishRankConstant;
import com.sky.constant.MessageConstant;
import com.sky.constant.RedisConstant;
import com.sky.context.BaseContext;
import com.sky.dto.DishSalesDTO;
import com.sky.entity.Dish;
import com.sky.exception.BaseException;
import com.sky.mapper.DishMapper;
import com.sky.mapper.OrderMapper;
import com.sky.service.DishRankService;
import com.sky.vo.DishRankVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.DefaultTypedTuple;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 菜品排行榜
 * <p>
 * 两个维度的数据来源刻意做得不一样，因为它们的特点不一样：
 * <ul>
 *   <li><b>人气榜</b>：来自点赞流水 ZSet（`dish:like:log`，score = 点赞时间戳）。
 *       点赞是用户行为，要「点完就能在榜单上看到」，所以查询时按时间窗口把流水捞出来现算。</li>
 *   <li><b>销量榜</b>：来自定时任务写好的 ZSet（`dish:rank:sales:{周期}`）。
 *       销量要对 order / order_detail 做聚合，查询代价高，而榜单是读多写少的展示数据，
 *       所以由 {@code DishRankTask} 定时算一次，查询直接 ZREVRANGE。</li>
 * </ul>
 * 两者在查询层被统一成「dishId -> 分值」，所以对外只有一个接口
 */
@Service
@Slf4j
public class DishRankServiceImpl implements DishRankService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private OrderMapper orderMapper;

    /**
     * 查询排行榜
     *
     * @param type       榜单维度：hot 人气 / sales 销量
     * @param period     统计周期：day 今日 / week 近7天 / all 累计
     * @param limit      返回条数
     * @param fillLiked  是否回填「当前登录者有没有给这道菜点过赞」
     *                   <p>
     *                   用户端要（显示自己赞没赞过），管理端不要 —— 管理端登录的是员工，
     *                   BaseContext 里放的是员工id，拿它去查用户点赞等于把员工当成用户，结果没意义
     * @return 按分值倒序的榜单
     */
    @Override
    public List<DishRankVO> list(String type, String period, Integer limit, boolean fillLiked) {
        //先校验参数：类型或周期写错了要明确报错，而不是悄悄返回一个空榜单
        checkType(type);
        checkPeriod(period);

        int size = normalizeLimit(limit);
        Map<Long, Integer> scoreMap;
        if (DishRankConstant.TYPE_HOT.equals(type)) {
            scoreMap = hotRank(period, size);
        } else {
            scoreMap = salesRank(period, size);
        }
        return buildRankList(scoreMap, fillLiked);
    }

    /**
     * 重新计算三个周期的销量榜，全量覆盖写入 Redis
     */
    @Override
    public int syncSalesRank() {
        int total = 0;
        for (String period : Arrays.asList(DishRankConstant.PERIOD_DAY,
                DishRankConstant.PERIOD_WEEK, DishRankConstant.PERIOD_ALL)) {
            LocalDateTime begin = windowBegin(period);
            List<DishSalesDTO> salesList = orderMapper.getDishSales(begin, null);
            String key = RedisConstant.DISH_RANK_SALES_PREFIX + period;

            //全量覆盖：必须先删掉旧的，否则"昨天卖得好、今天一份没卖"的菜会一直挂在今日榜上
            stringRedisTemplate.delete(key);
            if (salesList == null || salesList.isEmpty()) {
                continue;
            }

            Set<ZSetOperations.TypedTuple<String>> tuples = new LinkedHashSet<>();
            for (DishSalesDTO sales : salesList) {
                if (sales.getDishId() == null || sales.getSales() == null) {
                    continue;
                }
                tuples.add(new DefaultTypedTuple<>(String.valueOf(sales.getDishId()),
                        sales.getSales().doubleValue()));
            }
            if (tuples.isEmpty()) {
                continue;
            }
            stringRedisTemplate.opsForZSet().add(key, tuples);
            //累计榜不过期；今日/近7天加个兜底 TTL，万一定时任务长期没跑，也不至于留着一份很旧的数据
            if (!DishRankConstant.PERIOD_ALL.equals(period)) {
                stringRedisTemplate.expire(key,
                        Duration.ofDays(DishRankConstant.SALES_RANK_TTL_DAYS));
            }
            total += tuples.size();
        }
        return total;
    }

    /* ==================== 两个维度的取数 ==================== */

    /**
     * 人气榜：把时间窗口内的点赞流水捞出来，按菜品聚合计数
     * <p>
     * 窗口内一共几千条流水的时候这么算很划算；量再大就得换成
     * 「按天分 Key」或者「定时预聚合」，而不是把这个上限调大
     */
    private Map<Long, Integer> hotRank(String period, int size) {
        long begin = windowBeginMillis(period);
        Set<String> members = stringRedisTemplate.opsForZSet().rangeByScore(
                RedisConstant.DISH_LIKE_LOG_KEY, begin, System.currentTimeMillis(),
                0, RedisConstant.DISH_LIKE_LOG_MAX);

        Map<Long, Integer> counter = new HashMap<>();
        if (members == null || members.isEmpty()) {
            return counter;
        }
        for (String member : members) {
            Long dishId = parseDishId(member);
            if (dishId != null) {
                counter.merge(dishId, 1, Integer::sum);
            }
        }
        return topN(counter, size);
    }

    /**
     * 销量榜：定时任务已经把结果按 ZSet 存好了，这里直接按分值倒序取前 N 条
     */
    private Map<Long, Integer> salesRank(String period, int size) {
        String key = RedisConstant.DISH_RANK_SALES_PREFIX + period;
        //reverseRangeWithScores 返回的本身就是有序集合（按 score 从大到小）
        Set<ZSetOperations.TypedTuple<String>> tuples =
                stringRedisTemplate.opsForZSet().reverseRangeWithScores(key, 0, size - 1);

        Map<Long, Integer> scoreMap = new LinkedHashMap<>();
        if (tuples == null || tuples.isEmpty()) {
            return scoreMap;
        }
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            Long dishId = parseDishId(tuple.getValue());
            if (dishId == null || tuple.getScore() == null) {
                continue;
            }
            scoreMap.put(dishId, tuple.getScore().intValue());
        }
        return scoreMap;
    }

    /* ==================== 工具方法 ==================== */

    /**
     * 补齐菜品信息，组装成给前端的名次列表
     */
    private List<DishRankVO> buildRankList(Map<Long, Integer> scoreMap, boolean fillLiked) {
        List<DishRankVO> result = new ArrayList<>();
        if (scoreMap == null || scoreMap.isEmpty()) {
            return result;
        }

        //一次把菜品查出来，别在循环里逐条查库
        Map<Long, Dish> dishMap = dishMapper.selectBatchIds(scoreMap.keySet()).stream()
                .collect(Collectors.toMap(Dish::getId, Function.identity()));

        Long loginId = BaseContext.getCurrentId();
        int rank = 1;
        for (Map.Entry<Long, Integer> entry : scoreMap.entrySet()) {
            Dish dish = dishMap.get(entry.getKey());
            if (dish == null) {
                //菜品被删了：直接跳过、且不占名次，榜单里不该出现空白项
                continue;
            }
            boolean liked = false;
            if (fillLiked && loginId != null) {
                liked = Boolean.TRUE.equals(stringRedisTemplate.opsForSet().isMember(
                        RedisConstant.DISH_LIKED_PREFIX + dish.getId(), String.valueOf(loginId)));
            }
            result.add(DishRankVO.builder()
                    .rank(rank++)
                    .dishId(dish.getId())
                    .dishName(dish.getName())
                    .dishImage(dish.getImage())
                    .price(dish.getPrice())
                    .score(entry.getValue())
                    .liked(liked)
                    .build());
        }
        return result;
    }

    /**
     * 按分值倒序取前 N 名；分值相同时再按菜品id排一下，
     * 让同一个榜单每次返回的顺序都一样（不然测试和前端都难受）
     */
    private Map<Long, Integer> topN(Map<Long, Integer> counter, int size) {
        return counter.entrySet().stream()
                .sorted(Map.Entry.<Long, Integer>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(size)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                        (a, b) -> a, LinkedHashMap::new));
    }

    /**
     * 统计窗口的起点。累计榜返回 null（表示不限时间）
     */
    private LocalDateTime windowBegin(String period) {
        LocalDate today = LocalDate.now();
        if (DishRankConstant.PERIOD_DAY.equals(period)) {
            return today.atStartOfDay();
        }
        if (DishRankConstant.PERIOD_WEEK.equals(period)) {
            //近 7 天含今天，所以往前推 6 天
            return today.minusDays(DishRankConstant.WEEK_DAYS - 1L).atStartOfDay();
        }
        if (DishRankConstant.PERIOD_ALL.equals(period)) {
            return null;
        }
        throw new BaseException(MessageConstant.DISH_RANK_PERIOD_ERROR);
    }

    /**
     * 统计窗口起点的毫秒时间戳，给点赞流水的 score 用（累计榜从 0 开始）
     */
    private long windowBeginMillis(String period) {
        LocalDateTime begin = windowBegin(period);
        if (begin == null) {
            return 0L;
        }
        return begin.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    /**
     * 从 ZSet 成员里解析出菜品id
     * <p>
     * 两个榜单的成员格式不一样，这里统一处理：
     * - 点赞流水是「菜品id:用户id」（一个人对一道菜只算一条，所以要带上用户id）
     * - 销量榜就是纯「菜品id」
     * <p>
     * 解析不出来就返回 null（脏数据跳过，不能把整个榜单带崩）
     */
    private Long parseDishId(String member) {
        if (member == null) {
            return null;
        }
        int index = member.indexOf(':');
        String dishIdPart = index > 0 ? member.substring(0, index) : member;
        try {
            return Long.valueOf(dishIdPart.trim());
        } catch (NumberFormatException e) {
            log.warn("榜单里出现解析不了的成员：{}", member);
            return null;
        }
    }

    private void checkType(String type) {
        if (!DishRankConstant.TYPE_HOT.equals(type) && !DishRankConstant.TYPE_SALES.equals(type)) {
            throw new BaseException(MessageConstant.DISH_RANK_TYPE_ERROR);
        }
    }

    private void checkPeriod(String period) {
        if (!DishRankConstant.PERIOD_DAY.equals(period)
                && !DishRankConstant.PERIOD_WEEK.equals(period)
                && !DishRankConstant.PERIOD_ALL.equals(period)) {
            throw new BaseException(MessageConstant.DISH_RANK_PERIOD_ERROR);
        }
    }

    /**
     * 收敛条数：不传给默认值，传得太大截到上限，传 0 或负数也按默认值处理
     * <p>
     * 这里刻意不报错：limit 属于展示参数，前端传错不该 500，给个合理值就好
     */
    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return RedisConstant.DISH_RANK_DEFAULT_LIMIT;
        }
        return Math.min(limit, RedisConstant.DISH_RANK_MAX_LIMIT);
    }
}
