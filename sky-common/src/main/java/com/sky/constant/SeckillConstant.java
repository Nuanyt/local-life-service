package com.sky.constant;

/**
 * 秒杀相关常量
 */
public class SeckillConstant {

    /* ==================== 活动的发布状态（数据库里存的） ==================== */

    /**
     * 未发布：还没预热库存，C 端也看不到
     */
    public static final Integer ACTIVITY_NOT_PUBLISHED = 0;

    /**
     * 已发布：库存已预热到 Redis，进入可秒杀状态
     */
    public static final Integer ACTIVITY_PUBLISHED = 1;

    /* ==================== 活动的运行状态（按当前时间算出来的） ==================== */

    /**
     * 未开始
     */
    public static final Integer STATUS_NOT_STARTED = 0;

    /**
     * 进行中
     */
    public static final Integer STATUS_RUNNING = 1;

    /**
     * 已结束
     */
    public static final Integer STATUS_ENDED = 2;

    /* ==================== 下单锁的参数 ==================== */

    /**
     * 抢锁最多等待的秒数：等不到就提示"手速太快"，不无限期挂着线程
     */
    public static final long LOCK_WAIT_SECONDS = 2L;

    /**
     * 锁的持有时间（秒）：业务跑完会主动释放，这里只是兜底，
     * 万一释放失败（比如进程被 kill），锁最多 10 秒后自动过期，不会一直锁着
     */
    public static final long LOCK_LEASE_SECONDS = 10L;

    /* ==================== 异步下单的 Stream 参数 ==================== */

    /**
     * 订单消息流里消费组的名字
     * <p>
     * 消费组是 Stream 的「进度记录」：消息被哪个消费者取走、有没有确认，都记在组上。
     * 服务重启后靠它继续从上次的位置消费，不用从头再来
     */
    public static final String ORDER_STREAM_GROUP = "seckill-order-group";

    /**
     * 消费线程一次最多取多少条一起落库
     * <p>
     * 一次事务落一批，比「一条一个事务」少很多次数据库往返
     */
    public static final int ORDER_BATCH_SIZE = 20;

    /**
     * 轮询间隔（毫秒）：流里暂时没有新消息时，睡这么久再读
     * <p>
     * 这里故意不用 XREADGROUP 的 BLOCK 阻塞读：BLOCK 会把这条 Redis 连接占住，
     * 而 StringRedisTemplate 用的是 Lettuce 的共享连接，占住之后其它所有 Redis 操作都得排队。
     * 定时轮询效果一样，代价只是每秒几次空查询，可以忽略
     */
    public static final long ORDER_POLL_INTERVAL_MILLIS = 200L;

    /**
     * 启动时最多补处理多少条「已投递但未确认」的消息
     * <p>
     * 上次服务挂掉时，可能有消息已经取走但还没落库、没 ACK。
     * 启动时先把这些补上，兜住重启丢单的问题
     */
    public static final int ORDER_PENDING_MAX = 1000;

    /* ==================== 超时未支付的库存回补 ==================== */

    /**
     * 秒杀订单的支付超时时间（分钟）
     * <p>
     * 与 OrderTask 里普通订单的 15 分钟保持一致：对用户来说，
     * 不管是不是秒杀来的订单，待付款能等的时间应该是一样的
     */
    public static final int ORDER_TIMEOUT_MINUTES = 15;

    /**
     * 超时自动取消的取消原因
     * <p>
     * 文案与 OrderTask 完全一致，管理端和用户端看到的都是同一句
     */
    public static final String ORDER_TIMEOUT_CANCEL_REASON = "支付超时，自动取消";
}
