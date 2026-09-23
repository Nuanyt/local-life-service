package com.sky.constant;

import java.time.Duration;

/**
 * Redis 相关常量，统一管理 Key 前缀与过期时间
 * <p>
 * Key 命名规范：「业务:用途:标识」，例如菜品缓存 dish:cache:1。
 * 所有 Key 必须从本类取值，不允许在各层再出现硬编码字符串。
 */
public class RedisConstant {

    /* ==================== Key 前缀 ==================== */

    /**
     * 菜品缓存 Key 前缀，完整 Key 形如 dish:cache:分类id
     */
    public static final String DISH_CACHE_PREFIX = "dish:cache:";

    /**
     * 套餐缓存 Key 前缀，完整 Key 形如 setmeal:cache:分类id
     */
    public static final String SETMEAL_CACHE_PREFIX = "setmeal:cache:";

    /**
     * 分类缓存 Key 前缀，完整 Key 形如 category:cache:分类类型
     */
    public static final String CATEGORY_CACHE_PREFIX = "category:cache:";

    /**
     * 店铺营业状态 Key
     * <p>
     * 店铺营业状态属于业务状态而非缓存数据，因此不设置过期时间，只能由管理端显式修改
     */
    public static final String SHOP_STATUS_KEY = "shop:status";

    /* ==================== 互斥锁 ==================== */

    /**
     * 缓存重建互斥锁的 Key 前缀，完整 Key 形如 lock:dish:cache:1
     */
    public static final String CACHE_LOCK_PREFIX = "lock:";

    /* ==================== 批量清理通配符 ==================== */

    /**
     * 菜品缓存通配符，用于管理端改菜品后批量清理
     */
    public static final String DISH_CACHE_PATTERN = DISH_CACHE_PREFIX + "*";

    /**
     * 套餐缓存通配符
     */
    public static final String SETMEAL_CACHE_PATTERN = SETMEAL_CACHE_PREFIX + "*";

    /**
     * 分类缓存通配符
     */
    public static final String CATEGORY_CACHE_PATTERN = CATEGORY_CACHE_PREFIX + "*";

    /* ==================== 分布式 ID ==================== */

    /**
     * 分布式 ID 自增序列号的 Key 前缀，完整 Key 形如 id:seq:20260917
     * <p>
     * 按日期分键是为了让序列号每天从 1 重新开始，避免单个 Key 无限增长；
     * 不使用「业务:日期」的形式，否则同一秒内不同业务的首个请求会拿到相同序列号，
     * 拼出完全相同的 ID（RedisIdWorker 的注释里有详细说明）
     */
    public static final String ID_WORKER_KEY_PREFIX = "id:seq:";

    /* ==================== 登录会话 ==================== */

    /**
     * 登录会话 Key 前缀，完整 Key 形如 login:token:xxx
     * <p>
     * 会话 Key 直接用请求头里携带的那串令牌拼成，这样拦截器拿到请求头就能定位会话，
     * 不需要再解析令牌本身，令牌自身过期后会话仍然可以续期
     */
    public static final String LOGIN_TOKEN_PREFIX = "login:token:";

    /**
     * 会话中保存的用户 id 字段名，拦截器从这里取值写入 BaseContext
     */
    public static final String LOGIN_FIELD_ID = "id";

    /**
     * 会话中保存的微信 openid 字段名
     */
    public static final String LOGIN_FIELD_OPENID = "openid";

    /**
     * 会话中保存的用户昵称字段名
     */
    public static final String LOGIN_FIELD_NAME = "name";

    /**
     * 会话中保存的用户头像字段名
     */
    public static final String LOGIN_FIELD_AVATAR = "avatar";

    /**
     * 登录会话过期时间
     * <p>
     * 用户持续操作时由拦截器不断刷新；超过这个时间没有任何请求，会话自动失效
     */
    public static final Duration LOGIN_TOKEN_TTL = Duration.ofMinutes(30);

    /* ==================== 员工登录会话 ==================== */

    /**
     * 员工登录会话 Key 前缀，完整 Key 形如 login:emp:token:xxx
     * <p>
     * 员工端单独用一个前缀，和用户端会话互不干扰：两边的令牌名称、有效期、业务含义都不同
     */
    public static final String EMP_LOGIN_TOKEN_PREFIX = "login:emp:token:";

    /**
     * 「员工 -> 其名下所有令牌」的索引 Key 前缀，完整 Key 形如 login:emp:tokens:1
     * <p>
     * 修改密码后需要让该员工已签发的令牌全部失效，但会话 Key 是按令牌存的，
     * 光凭员工 id 找不到这些 Key，所以登录时额外登记一份索引
     */
    public static final String EMP_TOKEN_INDEX_PREFIX = "login:emp:tokens:";

    /**
     * 员工会话中保存的用户名（登录账号）字段名
     */
    public static final String EMP_LOGIN_FIELD_USERNAME = "username";

    /**
     * 员工会话中保存的姓名字段名
     */
    public static final String EMP_LOGIN_FIELD_NAME = "name";

    /**
     * 员工登录会话过期时间
     */
    public static final Duration EMP_LOGIN_TOKEN_TTL = Duration.ofMinutes(30);

    /* ==================== 优惠券 ==================== */

    /**
     * 领券幂等标记的 Key 前缀，完整 Key 形如 coupon:receive:{优惠券id}:{用户id}
     * <p>
     * 用 SETNX 抢占这个 Key 来拦住「同一用户重复领取」，
     * 过期时间取优惠券的剩余有效期，券过期后标记也随之释放
     */
    public static final String COUPON_RECEIVE_PREFIX = "coupon:receive:";

    /**
     * 领券标记的兜底过期时间
     * <p>
     * 优惠券没有设置结束时间（长期有效）时用它，避免标记永不过期
     */
    public static final Duration COUPON_RECEIVE_DEFAULT_TTL = Duration.ofDays(7);

    /* ==================== 秒杀 ==================== */

    /**
     * 秒杀库存的 Key 前缀，完整 Key 形如 seckill:stock:{活动id}
     * <p>
     * 用 Hash 保存：field = 菜品id，value = 剩余库存。
     * 一个活动可以有多道菜，因此按菜品维度分开存，扣减时用 HINCRBY 保证原子性；
     * 活动发布时从这里写入，结束时间到了由 TTL 自动清理
     */
    public static final String SECKILL_STOCK_PREFIX = "seckill:stock:";

    /**
     * 秒杀下单用户集合的 Key 前缀，完整 Key 形如 seckill:order:{活动id}:{菜品id}
     * <p>
     * 用 Set 保存「已经抢到该菜品」的 userId，脚本里用 SISMEMBER 判断一人一单，天然幂等；
     * 订单超时未支付时（Step17）会把这个用户从集合里移除，让用户可以重新抢
     */
    public static final String SECKILL_ORDER_PREFIX = "seckill:order:";

    /**
     * 秒杀订单消息流的 Key
     * <p>
     * 抢购成功后，Lua 脚本把订单消息 XADD 进这个 Stream，后台线程再慢慢落库。
     * 用 Stream 而不是内存队列：消息存在 Redis 里，服务重启不会丢，
     * 多个实例也能共用同一个队列排队消费
     */
    public static final String SECKILL_STREAM_KEY = "seckill:stream:orders";

    /**
     * 秒杀下单分布式锁的 Key 前缀，完整 Key 形如 lock:seckill:{活动id}:{菜品id}:{用户id}
     * <p>
     * 锁按「活动 + 菜品 + 用户」维度分，同一个用户抢同一道菜才会排队，
     * 不同用户之间互不影响，锁的冲突面尽量小
     */
    public static final String LOCK_SECKILL_PREFIX = "lock:seckill:";

    /* ==================== 菜品点赞 ==================== */

    /**
     * 菜品点赞集合的 Key 前缀，完整 Key 形如 dish:liked:{菜品id}
     * <p>
     * 用 Set 保存「给这道菜点过赞」的 userId：
     * - 判断某人点没点过 → SISMEMBER
     * - 点赞数 → SCARD
     * - 重复点赞 → SADD 加同一个成员不会叠加，天然幂等，不用自己写去重
     * <p>
     * 不设过期时间：点赞是长期数据，不能像缓存那样到点就没了。
     * 真丢了也能重新点，所以这里没有再落一份库
     */
    public static final String DISH_LIKED_PREFIX = "dish:liked:";

    /* ==================== 排行榜 ==================== */

    /**
     * 点赞流水（人气榜的数据来源）
     * <p>
     * ZSet：member = {菜品id}:{用户id}，score = 点赞时间戳（毫秒）
     * <p>
     * 为什么 score 放时间戳而不是直接放"点赞数"：一个 Key 就能用 ZRANGEBYSCORE 切出任意时间窗口的点赞，
     * 日榜/周榜/总榜共用同一份数据，不用为每个周期各维护一个还要管过期时间的计数 Key。
     * 代价是查询时要按菜品聚合一次，菜量小的时候完全划算
     */
    public static final String DISH_LIKE_LOG_KEY = "dish:like:log";

    /**
     * 点赞流水的分页读取上限
     * <p>
     * 人气榜查询要把窗口内的流水捞出来聚合成"每道菜被赞了多少次"。
     * 这里设一个上限兜底，避免窗口特别大时一次性把几十万条流水读进来。
     * 真到了这个量级，正确做法是按天分 Key 或者定时预聚合，而不是把上限调大
     */
    public static final long DISH_LIKE_LOG_MAX = 5000L;

    /**
     * 销量榜的 Key 前缀，完整 Key 形如 dish:rank:sales:{周期}
     * <p>
     * ZSet：member = 菜品id，score = 销量。由 DishRankTask 定时从数据库同步过来。
     * 销量要从 order / order_detail 聚合，查询代价不低；而榜单是"读多写少"的展示数据，
     * 所以定时算一次写进 Redis，所有请求直接 ZREVRANGE 就行
     */
    public static final String DISH_RANK_SALES_PREFIX = "dish:rank:sales:";

    /**
     * 榜单默认返回条数 / 允许的最大条数
     */
    public static final int DISH_RANK_DEFAULT_LIMIT = 10;
    public static final int DISH_RANK_MAX_LIMIT = 50;

    /* ==================== 接口幂等 ==================== */

    /**
     * 幂等 token 的 Key 前缀，完整 Key 形如 order:idempotent:{用户id}:{token}
     * <p>
     * 进下单页时发一个 token 存进来，提交订单时把它读出来并删掉：
     * 读得到说明是第一次提交，读不到说明这次提交是重复点击，直接拦掉
     */
    public static final String IDEMPOTENT_PREFIX = "order:idempotent:";

    /**
     * 幂等 token 的有效期
     * <p>
     * 用户在结算页磨蹭太久（超过这个时间）再提交就会提示重新进入，
     * 属于刻意设的：token 留太久，一个被人抄走的 token 就能一直用
     */
    public static final Duration IDEMPOTENT_TTL = Duration.ofMinutes(30);

    /* ==================== 每日签到 ==================== */

    /**
     * 签到 BitMap 的 Key 前缀，完整 Key 形如 sign:{用户id}:{yyyyMM}
     * <p>
     * 用 BitMap 记录某个用户某个月的签到情况：offset = 当月第几天减一（0 号是 1 号），
     * 值为 1 表示那天签到了。一个用户一个月只占一个 Key，一年 12 个，存储极省。
     * <p>
     * 不设过期时间：签到是长期数据，跨月统计连续天数时还要回看上一个月的 Key，
     * 设 TTL 反而会把上月的签到记录弄丢、把连续天数算断
     */
    public static final String SIGN_PREFIX = "sign:";

    /* ==================== 运营访问统计（UV / PV） ==================== */

    /**
     * 每日 PV 计数的 Key 前缀，完整 Key 形如 stats:pv:20260922
     * <p>
     * 用 String + INCR 计数：PV 就是「请求了多少次」，每来一个用户端请求加一即可
     */
    public static final String STATS_PV_PREFIX = "stats:pv:";

    /**
     * 每日 UV 的 Key 前缀，完整 Key 形如 stats:uv:20260922
     * <p>
     * 用 HyperLogLog（PFADD / PFCOUNT）统计独立访客：不管一天来多少人，
     * 一个 Key 固定只占 12KB 内存，代价是有 0.81% 的标准误差（方案要求 < 1%，成立）。
     * 成员用「登录用户 id」优先、未登录取 IP 兜底
     */
    public static final String STATS_UV_PREFIX = "stats:uv:";

    /**
     * 访问统计 Key 的保留天数
     * <p>
     * 看板一般只看近 30 天，留 90 天足够回看；过期自动清理，不会无限增长
     */
    public static final Duration STATS_KEEP_TTL = Duration.ofDays(90);

    /* ==================== 定时任务分布式锁 ==================== */

    /**
     * 定时任务分布式锁的 Key 前缀，完整 Key 形如 lock:task:order:timeout
     * <p>
     * 多实例部署时 {@code @Scheduled} 在**每个实例上都会触发**，同一个任务会被重复执行：
     * 超时订单被两个实例各扫一遍、销量榜被算两遍。用同一把锁把任务体串起来，
     * 只有一个实例真正干活，其余实例抢不到锁直接跳过
     */
    public static final String LOCK_TASK_PREFIX = "lock:task:";

    /**
     * 任务锁的持有时间，**按任务各自的周期取值，且必须略小于周期**
     * <p>
     * ⚠️ 关键：这类任务只跑几毫秒，所以**不能在任务跑完之后主动解锁**。
     * 实测两个实例同时触发时，先到的实例 5ms 就跑完并释放了锁，后到的实例晚 7ms 才抢，
     * 那时锁已经没了 —— 两个实例照样各执行一遍，锁等于白加。
     * 正确做法是让锁把**整个周期**占住：同周期的第二个实例一定抢不到，
     * 而下一个周期开始时锁已自动过期，不影响正常执行。
     * 取值比周期短一点，是为了给「上一轮的锁过期」留出余量
     */
    public static final long TASK_LEASE_SECONDS_1MIN = 55L;

    public static final long TASK_LEASE_SECONDS_5MIN = 280L;

    public static final long TASK_LEASE_SECONDS_DAILY = 1800L;

    /* ==================== 消息通知（WebSocket 集群广播） ==================== */

    /**
     * 通知消息的 Redis 频道名
     * <p>
     * 单机时，产生订单的节点直接把消息推给连着自己的客户端就够了；一旦多实例部署，
     * 商家端可能连在 A 节点、订单却在 B 节点产生，B 节点手里没有这条会话，消息就丢了。
     * 所以改成「先发频道、各节点订阅后再推自己的会话」：每个节点都订阅这个频道，
     * 谁产生消息都发到这里，各节点收到后各自推给自己连着的客户端
     */
    public static final String NOTIFY_CHANNEL = "notify:channel";

    /* ==================== 接口限流 ==================== */

    /**
     * 限流令牌桶的 Key 前缀，完整 Key 形如 rate:limit:ip:127.0.0.1:adminLogin
     * <p>
     * 桶状态（剩余令牌数 + 上次补充时间）用 Hash 存在这个 Key 里，由 {@code rateLimit.lua} 读写。
     * Key 里带上「维度 + 标识 + 用途」，这样不同接口、不同用户/IP 各用各的桶，互不影响
     */
    public static final String RATE_LIMIT_PREFIX = "rate:limit:";

    /* ==================== 报表缓存 ==================== */

    /**
     * 报表结果的缓存 Key 前缀，完整 Key 形如 report:cache:turnover:2026-09-01:2026-09-30
     * <p>
     * 报表是典型的「读多写少」：日期区间定下来，结果就是确定的。
     * 但后端每次都要按天循环查库（查 30 天就得跑 30 次聚合查询），缓存一层能把这些重复计算全挡掉
     */
    public static final String REPORT_CACHE_PREFIX = "report:cache:";

    /**
     * 报表缓存的有效期
     * <p>
     * 取 5 分钟：今天的报表会随新订单变化，但没必要为了实时性把库打死；历史日期的报表本就是不变的
     */
    public static final Duration REPORT_CACHE_TTL = Duration.ofMinutes(5);

    /* ==================== 过期时间 ==================== */

    /**
     * 菜品缓存基础过期时间
     */
    public static final Duration DISH_CACHE_TTL = Duration.ofMinutes(30);

    /**
     * 套餐缓存基础过期时间
     */
    public static final Duration SETMEAL_CACHE_TTL = Duration.ofMinutes(30);

    /**
     * 分类缓存基础过期时间
     */
    public static final Duration CATEGORY_CACHE_TTL = Duration.ofMinutes(60);

    /**
     * 空值缓存过期时间（防缓存穿透）
     * <p>
     * 数据库中没有对应数据时，往缓存写一个空值标记，短时间内不再重复打库。
     * 时间故意取得比正常缓存短，避免库中新增数据后长时间查不到
     */
    public static final Duration CACHE_NULL_TTL = Duration.ofMinutes(2);

    /**
     * 缓存重建互斥锁的过期时间，防止持锁线程宕机后锁一直不释放
     */
    public static final Duration CACHE_LOCK_TTL = Duration.ofSeconds(10);

    /**
     * 抢缓存重建锁的等待超时时间（毫秒）
     * <p>
     * 抢不到锁说明已有线程在重建缓存，等待期间不断重试抢锁并顺便看缓存是否已经可用；
     * 超过这个时间还没成功，就降级为直接查库，保证接口不会一直卡住
     */
    public static final long CACHE_LOCK_WAIT_MILLIS = 1000L;

    /**
     * 缓存过期时间的随机抖动上限（分钟）
     * <p>
     * 在基础过期时间上再叠加一个 1~N 分钟的随机值，让同一批写入的缓存 Key 不在同一时刻失效，
     * 避免它们集体失效时大量请求同时打到数据库（缓存雪崩）
     */
    public static final int CACHE_TTL_RANDOM_MINUTES = 10;
}
