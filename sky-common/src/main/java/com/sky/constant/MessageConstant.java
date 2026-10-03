package com.sky.constant;

/**
 * 信息提示常量类
 */
public class MessageConstant {

    public static final String PASSWORD_ERROR = "密码错误";
    public static final String ACCOUNT_NOT_FOUND = "账号不存在";
    public static final String ACCOUNT_LOCKED = "账号被锁定";
    public static final String ALREADY_EXIST = "已存在";
    public static final String UNKNOWN_ERROR = "未知错误";
    public static final String USER_NOT_LOGIN = "用户未登录";
    public static final String CATEGORY_BE_RELATED_BY_SETMEAL = "当前分类关联了套餐,不能删除";
    public static final String CATEGORY_BE_RELATED_BY_DISH = "当前分类关联了菜品,不能删除";
    public static final String SHOPPING_CART_IS_NULL = "购物车数据为空，不能下单";
    public static final String ADDRESS_BOOK_IS_NULL = "用户地址为空，不能下单";
    public static final String LOGIN_FAILED = "登录失败";
    public static final String UPLOAD_FAILED = "文件上传失败";
    public static final String SETMEAL_ENABLE_FAILED = "套餐内包含未启售菜品，无法启售";
    public static final String PASSWORD_EDIT_FAILED = "密码修改失败";
    public static final String DISH_ON_SALE = "起售中的菜品不能删除";
    public static final String SETMEAL_ON_SALE = "起售中的套餐不能删除";
    public static final String DISH_BE_RELATED_BY_SETMEAL = "当前菜品关联了套餐,不能删除";
    public static final String ORDER_STATUS_ERROR = "订单状态错误";
    public static final String ORDER_NOT_FOUND = "订单不存在";
    public static final String DISH_NOT_FOUND = "菜品不存在";
    public static final String REVIEW_ORDER_NOT_FOUND = "订单不存在";
    public static final String REVIEW_ORDER_STATUS_ERROR = "只有已完成的订单才能评价";
    public static final String REVIEW_NOT_BELONG_TO_USER = "不能评价别人的订单";
    public static final String REVIEW_ALREADY_EXISTS = "该订单已经评价过了";
    public static final String REVIEW_EMPTY_CONTENT = "评价内容和晒单图片不能同时为空";
    public static final String REVIEW_SCORE_INVALID = "评分只能是 1~5 分";
    public static final String REVIEW_DISH_EMPTY = "请至少选择一道菜进行评分";
    public static final String REVIEW_DISH_NOT_IN_ORDER = "只能评价这个订单里的菜品";
    public static final String REVIEW_DISH_DUPLICATE = "同一道菜不能重复评分";
    public static final String REVIEW_CONTENT_TOO_LONG = "评价内容不能超过 500 字";
    public static final String REVIEW_NOT_FOUND = "评价不存在";
    public static final String UPLOAD_FILE_EMPTY = "上传文件不能为空";
    public static final String UPLOAD_IMAGE_TYPE_ERROR = "只能上传 jpg/jpeg/png/gif/webp 格式的图片";
    public static final String UPLOAD_IMAGE_TOO_LARGE = "图片大小不能超过 5MB";
    public static final String DISH_RANK_TYPE_ERROR = "排行榜类型不正确，只支持 hot(人气) 和 sales(销量)";
    public static final String DISH_RANK_PERIOD_ERROR = "排行榜周期不正确，只支持 day(今日)、week(近7天)、all(累计)";
    public static final String REPEAT_SUBMIT = "订单正在处理中，请勿重复提交";
    public static final String IDEMPOTENT_TOKEN_MISSING = "页面已失效，请返回购物车重新下单";
    public static final String COUPON_NOT_FOUND = "优惠券不存在";
    public static final String COUPON_UNAVAILABLE = "优惠券已停用或不在可领取时间内";
    public static final String COUPON_ALREADY_RECEIVED = "每人限领一张，您已经领取过该优惠券";
    public static final String COUPON_OUT_OF_STOCK = "优惠券已被领完";
    public static final String COUPON_ON_SALE = "启用中的优惠券不能删除";
    public static final String COUPON_BE_RELATED_BY_USER = "已有用户领取该优惠券，不能删除";
    public static final String COUPON_ALREADY_FINISHED = "优惠券已结束，如需继续投放请先把截止时间改到未来";
    public static final String SECKILL_ACTIVITY_NOT_FOUND = "秒杀活动不存在";
    public static final String SECKILL_DISH_EMPTY = "请至少选择一道参与秒杀的菜品";
    public static final String SECKILL_STOCK_INVALID = "秒杀库存必须是大于0的整数";
    public static final String SECKILL_TIME_ERROR = "活动结束时间必须晚于开始时间";
    public static final String SECKILL_ALREADY_PUBLISHED = "活动已发布，不能重复发布";
    public static final String SECKILL_ALREADY_ENDED = "活动已经结束，无法发布";
    public static final String SECKILL_ACTIVITY_ON_SALE = "已发布的活动不能删除";
    public static final String SECKILL_OUT_OF_STOCK = "手慢了，秒杀商品已被抢光";
    public static final String SECKILL_ALREADY_ORDERED = "每人限抢一份，您已经抢到过该商品";
    public static final String SECKILL_NOT_PUBLISHED = "秒杀活动尚未开始或已经结束";
    public static final String SECKILL_PERIOD_ERROR = "当前不在秒杀时间段内";
    public static final String SECKILL_ORDER_FAILED = "秒杀下单失败，请稍后重试";
    public static final String SECKILL_DISH_NOT_IN_ACTIVITY = "该菜品不在秒杀活动里";
    public static final String SECKILL_LOCK_BUSY = "排队的人有点多，请稍后再试";
    public static final String SECKILL_QUEUE_FULL = "当前抢购人数过多，请稍后再试";
    public static final String SIGN_ALREADY = "今天已经签过到了，明天再来吧";
    public static final String SIGN_GIFT_NOT_FOUND = "兑换的奖励不存在";
    public static final String SIGN_GIFT_DISABLED = "该奖励已下架";
    public static final String SIGN_GIFT_OUT_OF_STOCK = "该奖励已被兑换完";
    public static final String SIGN_POINTS_NOT_ENOUGH = "积分不足";
    public static final String SIGN_EXCHANGE_FAILED = "兑换失败，请稍后重试";
    public static final String RATE_LIMIT_EXCEEDED = "请求过于频繁，请稍后再试";
}

