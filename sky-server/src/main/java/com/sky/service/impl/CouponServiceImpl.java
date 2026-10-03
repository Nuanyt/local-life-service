package com.sky.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sky.constant.CouponConstant;
import com.sky.constant.MessageConstant;
import com.sky.constant.RedisConstant;
import com.sky.constant.StatusConstant;
import com.sky.context.BaseContext;
import com.sky.dto.CouponDTO;
import com.sky.dto.CouponPageQueryDTO;
import com.sky.entity.Coupon;
import com.sky.entity.UserCoupon;
import com.sky.exception.CouponBusinessException;
import com.sky.exception.DeletionNotAllowedException;
import com.sky.mapper.CouponMapper;
import com.sky.mapper.UserCouponMapper;
import com.sky.result.PageResult;
import com.sky.service.CouponService;
import com.sky.vo.CouponVO;
import com.sky.vo.UserCouponVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Slf4j
public class CouponServiceImpl implements CouponService {

    @Autowired
    private CouponMapper couponMapper;
    @Autowired
    private UserCouponMapper userCouponMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 管理端：新增优惠券
     *
     * @param couponDTO
     */
    @Override
    public void save(CouponDTO couponDTO) {
        Coupon coupon = new Coupon();
        BeanUtils.copyProperties(couponDTO, coupon);
        //新券的可领数量等于发行总量
        coupon.setStock(couponDTO.getTotal());
        if (coupon.getStatus() == null) {
            //结束时间已经被填成过去时，直接存成「已结束」，
            //否则会出现「建出来就是启用中，但谁都领不到」的券
            coupon.setStatus(isExpired(couponDTO.getEndTime())
                    ? CouponConstant.TEMPLATE_STATUS_FINISHED
                    : StatusConstant.ENABLE);
        }
        couponMapper.insert(coupon);
    }

    /**
     * 管理端：优惠券分页查询
     *
     * @param couponPageQueryDTO
     * @return
     */
    @Override
    public PageResult pageQuery(CouponPageQueryDTO couponPageQueryDTO) {
        //先结算一次到期券再查：定时任务是每分钟跑一次，
        //万一管理员刚好卡在两次执行之间打开页面，这里也能看到正确的「已结束」
        finishExpiredCoupons();

        PageHelper.startPage(couponPageQueryDTO.getPage(), couponPageQueryDTO.getPageSize());
        Page<Coupon> page = couponMapper.pageQuery(couponPageQueryDTO);
        return new PageResult(page.getTotal(), page.getResult());
    }

    /**
     * 管理端：根据id查询优惠券
     *
     * @param id
     * @return
     */
    @Override
    public Coupon getById(Long id) {
        Coupon coupon = couponMapper.selectById(id);
        if (coupon == null) {
            throw new CouponBusinessException(MessageConstant.COUPON_NOT_FOUND);
        }
        return coupon;
    }

    /**
     * 管理端：修改优惠券
     * <p>
     * 只允许改名称、门槛、面额、有效期与说明这些信息；
     * 发行总量与剩余数量不在这里改，避免把已发出的券数量改乱
     *
     * @param couponDTO
     */
    @Override
    public void update(CouponDTO couponDTO) {
        Coupon coupon = new Coupon();
        BeanUtils.copyProperties(couponDTO, coupon);

        //已结束的券被管理员延期到未来时，自动恢复成启用中。
        //不这么做的话，管理员明明把截止时间改到了明天，券却还停在「已结束」，
        //用户永远领不到，看起来像没保存成功
        Coupon old = couponMapper.selectById(couponDTO.getId());
        if (old != null
                && CouponConstant.TEMPLATE_STATUS_FINISHED.equals(old.getStatus())
                && !isExpired(couponDTO.getEndTime())) {
            coupon.setStatus(StatusConstant.ENABLE);
        }

        couponMapper.updateById(coupon);
    }

    /**
     * 管理端：启用或停用优惠券
     * <p>
     * 「已结束」的券不给直接启用：它的截止时间已经过去了，启用只是让页面好看，
     * 用户那边照样领不到（领券中心按有效期过滤）。要继续投放应该走修改流程，
     * 把截止时间改到未来，修改时会自动恢复成启用中
     *
     * @param status
     * @param id
     */
    @Override
    public void startOrStop(Integer status, Long id) {
        if (StatusConstant.ENABLE.equals(status)) {
            Coupon coupon = couponMapper.selectById(id);
            if (coupon != null && CouponConstant.TEMPLATE_STATUS_FINISHED.equals(coupon.getStatus())) {
                throw new CouponBusinessException(MessageConstant.COUPON_ALREADY_FINISHED);
            }
        }
        Coupon coupon = Coupon.builder()
                .id(id)
                .status(status)
                .build();
        couponMapper.updateById(coupon);
    }

    /**
     * 管理端：删除优惠券
     *
     * @param id
     */
    @Override
    public void delete(Long id) {
        Coupon coupon = couponMapper.selectById(id);
        if (coupon == null) {
            //已经不存在就当作删除成功，保证重复调用不出错
            return;
        }
        if (StatusConstant.ENABLE.equals(coupon.getStatus())) {
            throw new DeletionNotAllowedException(MessageConstant.COUPON_ON_SALE);
        }

        //已经有用户领取过的券不能删，否则用户的券会变成查不到的数据
        Long received = userCouponMapper.selectCount(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getCouponId, id));
        if (received != null && received > 0) {
            throw new DeletionNotAllowedException(MessageConstant.COUPON_BE_RELATED_BY_USER);
        }

        couponMapper.deleteById(id);
    }

    /**
     * 用户端：领券中心列表
     *
     * @return
     */
    @Override
    public List<CouponVO> listAvailable() {
        Long userId = BaseContext.getCurrentId();

        //1、查出当前可领取的券（启用中且处于有效期内）
        List<Coupon> coupons = couponMapper.listAvailable(LocalDateTime.now());
        if (coupons == null || coupons.isEmpty()) {
            return new ArrayList<>();
        }

        //2、一次查出当前用户已领过的券id，避免在循环里逐个查询
        Set<Long> receivedIds = userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                        .eq(UserCoupon::getUserId, userId))
                .stream()
                .map(UserCoupon::getCouponId)
                .collect(Collectors.toSet());

        //3、组装返回结果，标记哪些已经领过
        List<CouponVO> couponVOList = new ArrayList<>();
        for (Coupon coupon : coupons) {
            CouponVO couponVO = new CouponVO();
            BeanUtils.copyProperties(coupon, couponVO);
            couponVO.setReceived(receivedIds.contains(coupon.getId()));
            couponVOList.add(couponVO);
        }
        return couponVOList;
    }

    /**
     * 用户端：领取优惠券
     * <p>
     * 两道防线：Redis 的 SETNX 拦住重复领取，数据库的条件更新拦住超发；
     * 表上还有 (coupon_id, user_id) 唯一索引做最后兜底
     *
     * @param couponId
     */
    @Override
    public void receive(Long couponId) {
        Long userId = BaseContext.getCurrentId();
        LocalDateTime now = LocalDateTime.now();

        //1、校验优惠券本身是否可领
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null) {
            throw new CouponBusinessException(MessageConstant.COUPON_NOT_FOUND);
        }
        if (!StatusConstant.ENABLE.equals(coupon.getStatus())
                || (coupon.getStartTime() != null && coupon.getStartTime().isAfter(now))
                || (coupon.getEndTime() != null && coupon.getEndTime().isBefore(now))) {
            throw new CouponBusinessException(MessageConstant.COUPON_UNAVAILABLE);
        }

        //2、一人一券：抢占标记，抢不到说明这个用户已经领过了
        String key = RedisConstant.COUPON_RECEIVE_PREFIX + couponId + ":" + userId;
        Boolean success = stringRedisTemplate.opsForValue()
                .setIfAbsent(key, "1", buildReceiveTtl(coupon, now));
        if (!Boolean.TRUE.equals(success)) {
            throw new CouponBusinessException(MessageConstant.COUPON_ALREADY_RECEIVED);
        }

        //3、扣库存，返回 0 说明已经领完
        if (couponMapper.deductStock(couponId) == 0) {
            //没领到就把标记删掉，等补了库存还能再领
            stringRedisTemplate.delete(key);
            throw new CouponBusinessException(MessageConstant.COUPON_OUT_OF_STOCK);
        }

        //4、写入领取记录
        UserCoupon userCoupon = UserCoupon.builder()
                .couponId(couponId)
                .userId(userId)
                .status(CouponConstant.STATUS_UNUSED)
                .build();
        userCouponMapper.insert(userCoupon);
        log.info("用户{}领取优惠券{}成功", userId, couponId);
    }

    /**
     * 用户端：我的优惠券
     *
     * @return
     */
    @Override
    public List<UserCouponVO> listMine() {
        Long userId = BaseContext.getCurrentId();

        List<UserCoupon> userCoupons = userCouponMapper.selectList(new LambdaQueryWrapper<UserCoupon>()
                .eq(UserCoupon::getUserId, userId)
                .orderByDesc(UserCoupon::getCreateTime));
        if (userCoupons.isEmpty()) {
            return new ArrayList<>();
        }

        //一次把用到的券查出来，避免逐条查询
        List<Long> couponIds = userCoupons.stream()
                .map(UserCoupon::getCouponId)
                .collect(Collectors.toList());
        Map<Long, Coupon> couponMap = couponMapper.selectBatchIds(couponIds).stream()
                .collect(Collectors.toMap(Coupon::getId, Function.identity()));

        LocalDateTime now = LocalDateTime.now();
        List<UserCouponVO> userCouponVOList = new ArrayList<>();
        for (UserCoupon userCoupon : userCoupons) {
            Coupon coupon = couponMap.get(userCoupon.getCouponId());
            if (coupon == null) {
                continue;
            }
            userCouponVOList.add(UserCouponVO.builder()
                    .id(userCoupon.getId())
                    .couponId(userCoupon.getCouponId())
                    .name(coupon.getName())
                    .type(coupon.getType())
                    .threshold(coupon.getThreshold())
                    .discountAmount(coupon.getDiscountAmount())
                    .discountRate(coupon.getDiscountRate())
                    .status(resolveStatus(userCoupon, coupon, now))
                    .createTime(userCoupon.getCreateTime())
                    .startTime(coupon.getStartTime())
                    .endTime(coupon.getEndTime())
                    .build());
        }
        return userCouponVOList;
    }

    /**
     * 计算领券标记的过期时间
     * <p>
     * 券过期后标记就没有意义了，所以直接用到券结束时间的剩余时长；
     * 券没设结束时间（长期有效）时用一个兜底值，避免标记永不过期
     *
     * @param coupon 优惠券
     * @param now    当前时间
     * @return 过期时间
     */
    private Duration buildReceiveTtl(Coupon coupon, LocalDateTime now) {
        if (coupon.getEndTime() == null) {
            return RedisConstant.COUPON_RECEIVE_DEFAULT_TTL;
        }
        Duration ttl = Duration.between(now, coupon.getEndTime());
        //剩余时间太短时给一个下限，否则标记可能刚写进去就失效
        return ttl.compareTo(Duration.ofMinutes(1)) < 0 ? Duration.ofMinutes(1) : ttl;
    }

    /**
     * 计算用户券的展示状态
     * <p>
     * 库里存的是领取时的状态，展示时按当前时间再判断一次是否已经过期
     *
     * @param userCoupon 领取记录
     * @param coupon     优惠券
     * @param now        当前时间
     * @return 状态
     */
    private Integer resolveStatus(UserCoupon userCoupon, Coupon coupon, LocalDateTime now) {
        if (CouponConstant.STATUS_UNUSED.equals(userCoupon.getStatus())
                && coupon.getEndTime() != null && coupon.getEndTime().isBefore(now)) {
            return CouponConstant.STATUS_EXPIRED;
        }
        return userCoupon.getStatus();
    }

    /**
     * 把到期了的启用中优惠券置为「已结束」
     *
     * @return 本次被置为已结束的优惠券数量
     */
    @Override
    public int finishExpiredCoupons() {
        return couponMapper.finishExpired(LocalDateTime.now());
    }

    /**
     * 判断结束时间是否已经过去
     * <p>
     * 没填结束时间（null）表示长期有效，一律按「没过期」处理
     *
     * @param endTime 结束时间
     * @return true 表示已过期
     */
    private boolean isExpired(LocalDateTime endTime) {
        return endTime != null && endTime.isBefore(LocalDateTime.now());
    }
}
