package com.sky.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sky.constant.MessageConstant;
import com.sky.constant.RedisConstant;
import com.sky.constant.SignConstant;
import com.sky.constant.StatusConstant;
import com.sky.context.BaseContext;
import com.sky.entity.PointsGift;
import com.sky.entity.User;
import com.sky.entity.UserExchange;
import com.sky.entity.UserPoints;
import com.sky.exception.SignBusinessException;
import com.sky.mapper.PointsGiftMapper;
import com.sky.mapper.UserExchangeMapper;
import com.sky.mapper.UserMapper;
import com.sky.mapper.UserPointsMapper;
import com.sky.service.CouponService;
import com.sky.service.SignService;
import com.sky.vo.SignVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class SignServiceImpl implements SignService {

    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("yyyyMM");

    /**
     * 连续统计最多回看的天数，防止极端情况下死循环
     */
    private static final int MAX_LOOKBACK = 400;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private UserPointsMapper userPointsMapper;
    @Autowired
    private PointsGiftMapper pointsGiftMapper;
    @Autowired
    private UserExchangeMapper userExchangeMapper;
    @Autowired
    private CouponService couponService;

    /**
     * 每日签到
     * <p>
     * 幂等靠 SETBIT 的返回值：SETBIT 会返回「这一位之前的值」，
     * 只有返回 false（原本是 0）的那次请求才算「今天第一次签到」，其余请求都不再发分。
     * 这比「先 GETBIT 判断再 SETBIT」多一次原子性，天然挡住并发下的重复点击
     */
    @Override
    public SignVO sign() {
        Long userId = BaseContext.getCurrentId();
        LocalDate today = LocalDate.now();

        // 1、先算「今天还没签」时的连续天数（从昨天开始往前数），SETBIT 之后今天就会被算进去
        int before = countStreak(userId, today.minusDays(1));

        // 2、写签到位，返回值是这一位原本的值：false 表示今天是首次签到
        Boolean first = stringRedisTemplate.opsForValue()
                .setBit(signKey(userId, today), today.getDayOfMonth() - 1, true);
        if (Boolean.TRUE.equals(first)) {
            // 已经签过，不重复发分，直接返回当前状态
            log.info("用户{}今天已签到，跳过", userId);
            return buildStatus(userId, today, 0);
        }

        // 3、连续天数 = 昨天之前连续 + 今天
        int streak = before + 1;

        // 4、本次积分 = 基础分 + 里程碑额外分
        int gain = SignConstant.BASE_POINTS + milestoneBonus(streak);

        // 5、加积分 + 写流水
        addPoints(userId, gain, streak);
        log.info("用户{}签到成功，连续{}天，获得{}积分", userId, streak, gain);
        return buildStatus(userId, today, gain);
    }

    @Override
    public SignVO status() {
        Long userId = BaseContext.getCurrentId();
        return buildStatus(userId, LocalDate.now(), 0);
    }

    @Override
    public List<PointsGift> listGifts() {
        return pointsGiftMapper.selectList(new LambdaQueryWrapper<PointsGift>()
                .eq(PointsGift::getStatus, StatusConstant.ENABLE)
                .orderByAsc(PointsGift::getPoints));
    }

    /**
     * 积分兑换
     * <p>
     * 顺序：扣库存 -> 扣积分 -> 发放 -> 写流水与兑换记录，整段包在事务里。
     * 扣积分、扣库存都是条件更新（不够就影响 0 行），并发下也不会超扣；
     * 任一步失败抛异常，事务会把这些 DB 改动全部回滚。
     * <p>
     * 唯一不会随事务回滚的是「发券」里 Redis 的领券幂等标记，所以发券失败时手动清掉它，
     * 让用户可以重试
     */
    @Override
    @Transactional
    public void exchange(Long giftId) {
        Long userId = BaseContext.getCurrentId();

        PointsGift gift = pointsGiftMapper.selectById(giftId);
        if (gift == null) {
            throw new SignBusinessException(MessageConstant.SIGN_GIFT_NOT_FOUND);
        }
        if (!StatusConstant.ENABLE.equals(gift.getStatus())) {
            throw new SignBusinessException(MessageConstant.SIGN_GIFT_DISABLED);
        }

        // 1、扣库存（stock = -1 表示不限量，跳过）
        if (gift.getStock() != null && gift.getStock() >= 0) {
            if (pointsGiftMapper.deductStock(giftId) == 0) {
                throw new SignBusinessException(MessageConstant.SIGN_GIFT_OUT_OF_STOCK);
            }
        }

        // 2、扣积分（不足时影响 0 行，直接抛异常，前面扣的库存随事务回滚）
        if (userMapper.deductPoints(userId, gift.getPoints()) == 0) {
            throw new SignBusinessException(MessageConstant.SIGN_POINTS_NOT_ENOUGH);
        }

        // 3、发放：券类直接发到用户账户，礼品 / 菜品写一条待发放记录，线下核销
        //    receive 内部自己处理了幂等标记（领过不删、库存不足自己删），
        //    这里直接让它把异常抛出来，事务会连带把上面扣的库存、积分一起回滚
        Long targetId = gift.getTargetId();
        int status;
        if (SignConstant.GIFT_TYPE_COUPON.equals(gift.getType())) {
            couponService.receive(gift.getTargetId());
            status = SignConstant.EXCHANGE_STATUS_DONE;
        } else {
            status = SignConstant.EXCHANGE_STATUS_PENDING;
        }

        // 4、写积分消耗流水 + 兑换记录
        User user = userMapper.selectById(userId);
        userPointsMapper.insert(UserPoints.builder()
                .userId(userId)
                .type(SignConstant.POINTS_TYPE_COST)
                .points(gift.getPoints())
                .balance(user.getPoints())
                .source(SignConstant.SOURCE_EXCHANGE)
                .remark("积分兑换：" + gift.getName())
                .build());
        userExchangeMapper.insert(UserExchange.builder()
                .userId(userId)
                .giftId(giftId)
                .giftName(gift.getName())
                .giftType(gift.getType())
                .points(gift.getPoints())
                .targetId(targetId)
                .status(status)
                .build());
        log.info("用户{}兑换奖励{}成功，消耗{}积分", userId, gift.getName(), gift.getPoints());
    }

    @Override
    public List<UserPoints> listPoints() {
        Long userId = BaseContext.getCurrentId();
        return userPointsMapper.selectList(new LambdaQueryWrapper<UserPoints>()
                .eq(UserPoints::getUserId, userId)
                .orderByDesc(UserPoints::getCreateTime));
    }

    /**
     * 统计从 start 这天往前数、连续签到（含 start 当天）的天数
     * <p>
     * 判断规则：从某一天开始，逐天往历史查 BitMap，遇到第一个「未签到」就断。
     * 跨月靠 LocalDate.minusDays 自然处理：从 1 号往前减一天就是上个月的最后一天，
     * 拼出的 Key 也会自动换成上一个月的，所以跨月边界不用单独写分支
     */
    private int countStreak(Long userId, LocalDate start) {
        int count = 0;
        LocalDate cursor = start;
        for (int i = 0; i < MAX_LOOKBACK; i++) {
            Boolean signed = stringRedisTemplate.opsForValue()
                    .getBit(signKey(userId, cursor), cursor.getDayOfMonth() - 1);
            if (!Boolean.TRUE.equals(signed)) {
                break;
            }
            count++;
            cursor = cursor.minusDays(1);
        }
        return count;
    }

    /**
     * 签到 BitMap 的 Key：sign:{用户id}:{yyyyMM}
     */
    private String signKey(Long userId, LocalDate date) {
        return RedisConstant.SIGN_PREFIX + userId + ":" + date.format(MONTH_FMT);
    }

    /**
     * 连续签到里程碑的额外积分
     * <p>
     * 只在「刚好到达」里程碑的那天发放一次，其余天数只发基础分
     */
    private int milestoneBonus(int streak) {
        for (int i = 0; i < SignConstant.STREAK_MILESTONES.length; i++) {
            if (streak == SignConstant.STREAK_MILESTONES[i]) {
                return SignConstant.STREAK_BONUS[i];
            }
        }
        return 0;
    }

    /**
     * 组装签到状态：是否已签、连续天数、本月日历、积分余额
     */
    private SignVO buildStatus(Long userId, LocalDate today, int todayGain) {
        Boolean signed = stringRedisTemplate.opsForValue()
                .getBit(signKey(userId, today), today.getDayOfMonth() - 1);
        boolean isSigned = Boolean.TRUE.equals(signed);

        // 连续天数：今天已签就从今天数，否则从昨天数
        int streak = countStreak(userId, isSigned ? today : today.minusDays(1));

        User user = userMapper.selectById(userId);
        int balance = (user == null || user.getPoints() == null) ? 0 : user.getPoints();

        // 本月签到日历
        int days = today.lengthOfMonth();
        List<Integer> month = new ArrayList<>(days);
        for (int d = 1; d <= days; d++) {
            Boolean b = stringRedisTemplate.opsForValue().getBit(signKey(userId, today), d - 1);
            month.add(Boolean.TRUE.equals(b) ? 1 : 0);
        }

        return SignVO.builder()
                .userId(userId)
                .signed(isSigned)
                .streak(streak)
                .todayGain(todayGain)
                .balance(balance)
                .monthSigns(month)
                .build();
    }

    /**
     * 加积分并写一条「获得」流水
     */
    private void addPoints(Long userId, int points, int streak) {
        userMapper.addPoints(userId, points);
        User user = userMapper.selectById(userId);
        userPointsMapper.insert(UserPoints.builder()
                .userId(userId)
                .type(SignConstant.POINTS_TYPE_GAIN)
                .points(points)
                .balance(user.getPoints())
                .source(SignConstant.SOURCE_SIGN)
                .remark("连续签到" + streak + "天" + (milestoneBonus(streak) > 0 ? "（含连续奖励）" : ""))
                .build());
    }
}
