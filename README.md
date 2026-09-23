# 本地生活服务平台 · 外卖与到店一体化服务平台

> 「外卖交易底座」的完整业务底座 + 「社区运营模块」的社区化运营能力，融合并做了系统性工程加固。
> 一个能跑起来、能扛住并发、也能说清楚每个设计取舍的 Spring Boot 后端项目。

<p>
<img alt="Java" src="https://img.shields.io/badge/Java-8-007396?logo=openjdk&logoColor=white">
<img alt="Spring Boot" src="https://img.shields.io/badge/Spring%20Boot-2.7.3-6DB33F?logo=springboot&logoColor=white">
<img alt="MyBatis-Plus" src="https://img.shields.io/badge/MyBatis--Plus-3.5.3.1-1F6FEB">
<img alt="MySQL" src="https://img.shields.io/badge/MySQL-8.0-4479A1?logo=mysql&logoColor=white">
<img alt="Redis" src="https://img.shields.io/badge/Redis-5.0-DC382D?logo=redis&logoColor=white">
<img alt="Docker" src="https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white">
</p>

---

## 一、项目背景与定位

### 1.1 起点

项目源自两个经典教学项目：

| 原项目 | 它的核心能力 | 它的局限 |
|---|---|---|
| **外卖交易底座** | 完整的点餐交易闭环：菜品/套餐管理、购物车、下单支付、派送、数据看板 | 用户点完就走，没有留存与增长手段；缓存/会话/并发处理停留在课程级 |
| **社区运营模块** | 社区化运营：点赞、排行榜、评价晒单、关注、附近门店 | 只有「逛」没有「买」，缺少完整的交易与履约链路 |

### 1.2 整合后的定位

把两者揉成一个 **O2O 生活服务平台后端**：既保留外卖从「浏览 → 下单 → 支付 → 履约 → 评价」的完整交易链路，
又补齐让用户**愿意回来**的社区化与激励体系（点赞、榜单、晒单、签到积分、优惠券、秒杀）。

一句话概括：**「一次性的点餐工具」→「有留存与增长能力的生活服务平台」**。

### 1.3 三条改造主线

1. **功能融合**：把社区运营侧的社交能力嵌入外卖的业务动线上（评价绑定订单、榜单基于真实销量、积分兑换菜品/优惠券）。
2. **能力补齐**：高并发营销（秒杀、优惠券）、多级缓存、集群会话、跨节点消息广播。
3. **工程收口**：分布式锁、接口限流、索引与深分页优化、配置外置与容器化——补上「能上生产」的那部分。

### 1.4 量化成果（本机实测）

| 维度 | 结果 |
|---|---|
| 秒杀下单 | 同步 59.1ms → **异步 30.2ms**；P95 88.5ms → **35.6ms** |
| 报表聚合查询 | 59.5ms → **22.9ms（-61%）**（20 万行数据量下） |
| 深分页 `offset=40000` | 52.6ms → **0.42ms（-99%）** |
| 报表接口（带缓存） | 284ms → **8.4ms** |
| UV 统计精度 | HyperLogLog 灌 10000 访客估算 10041，**误差 0.41%**，内存 **12KB** |
| 代码规模 | 247 个 Java 文件 / **约 1.7 万行**；REST 接口 **113 个** |

---

## 二、技术栈

| 分类 | 选型 | 说明 |
|---|---|---|
| 语言/运行时 | Java 8 | 与课程环境一致，JDK 8u482 |
| 框架 | Spring Boot 2.7.3 · Spring MVC | 标准三层架构 |
| 持久层 | **MyBatis-Plus 3.5.3.1** · PageHelper · Druid | Mapper 继承 `BaseMapper`，XML 只留复杂查询 |
| 数据库 | **MySQL 8.0** | **21 张业务表**，配套 6 个建表/索引脚本 |
| 缓存/中间件 | **Redis 5.0** | 用到 String / Hash / Set / ZSet / **BitMap** / **HyperLogLog** / **Stream** 七种数据结构，外加 Pub-Sub 做消息广播 |
| 连接池 | Druid 1.2.1 | 带监控页 |
| 分布式锁 | **Redisson 3.17.7** | 纯 `redisson` 依赖，不用 starter（会顶掉 RedisTemplate 自动配置） |
| 消息/推送 | **Redis Stream** · **Spring 原生 WebSocket** | Stream 做秒杀削峰，Redis Pub-Sub 做跨节点消息广播 |
| 认证 | **JWT + Redis 会话托管** | 令牌只用于生成，校验走 Redis，因此支持续期/登出/踢下线 |
| AOP | 自定义 `@Idempotent` · `@RateLimit` · `@AutoFill` | 幂等、限流、公共字段填充 |
| 文档/工具 | Knife4j(Swagger) · POI · Lombok · Hutool | 接口文档 + Excel 报表导出 |
| 存储 | 本地磁盘（`LocalFileUtil` + `/uploads/**` 静态映射） | 保留了 OSS 配置类，可一键切回对象存储 |
| 部署 | **Dockerfile 多阶段构建** · **Docker Compose** · Nginx | MySQL + Redis + 应用 + Nginx 一键起 |

> ⚠️ Redis **必须 5.0+**：秒杀下单用的是 `XADD` 投递的 Redis Stream，5.0 才引入。
> 这是 `docker-compose.yml` 里把镜像锁到 `redis:5.0` 的原因。

---

## 三、模块与功能划分

### 3.1 三个代码模块

| 模块 | 职责 | 规模 |
|---|---|---|
| `sky-common` | 常量、工具类（缓存/锁/ID 生成/JWT）、通用异常、上下文、统一返回 | 47 文件 / 2.4k 行 |
| `sky-pojo` | 实体、DTO、VO | 83 文件 / 3.1k 行 |
| `sky-server` | 控制器、服务、Mapper、拦截器、切面、定时任务、WebSocket | 117 文件 / 11.6k 行 |

### 3.2 管理端（商家后台 / 员工端）

| 模块 | 能力 |
|---|---|
| 账号与权限 | 员工登录、会话托管、**强制登出**（改密码即踢下线） |
| 商品 | 分类、菜品（含口味）、套餐管理；起售/停售；图片上传 |
| 订单 | 接单/拒单/取消/派送/完成；订单状态统计；**WebSocket 实时来单提醒与催单** |
| 营销 | 优惠券模板与发放、秒杀活动管理、**积分奖励（礼品/券/菜品）配置** |
| 社区运营 | **订单评价查看与统计**（评分分布、按菜品维度）、菜品排行榜（人气/销量） |
| 数据 | 工作台看板、营业额/订单/用户报表、**运营 UV/PV 看板**、Excel 报表导出 |

### 3.3 用户端（微信小程序）

| 模块 | 能力 |
|---|---|
| 账号 | 微信登录（Redis 会话托管 + 自动续期） |
| 点餐 | 分类/菜品/套餐浏览、购物车、**下单（幂等防重）** 、模拟支付、地址簿、历史订单 |
| 营销 | **限时秒杀**（异步下单 + 超时回补库存）、优惠券领取与使用、**每日签到 + 积分兑换** |
| 社区 | **菜品点赞**、**人气/销量排行榜**、**订单评价与晒单广场**（按菜品评分 + 点赞） |
| 门店 | 营业状态查询 |

### 3.4 横切能力（不属于具体业务，但贯穿全站）

| 组件 | 位置 | 作用 |
|---|---|---|
| `RefreshTokenInterceptor` | order 0 | 拿请求头令牌查 Redis 会话 → 塞 `BaseContext` → 刷新 TTL |
| `LoginInterceptor` | order 1 | 只看 `BaseContext` 有没有值（支持两端复用） |
| `VisitStatisticsInterceptor` | order 2，仅 `/user/**` | PV(`INCR`) / UV(`PFADD`) 埋点，异常静默 |
| `IdempotentAspect` | AOP | 接口幂等（`DEL` 原子校验 + 失败归还 token） |
| `RateLimitAspect` | AOP | 令牌桶限流（Lua 原子执行） |
| `TaskLockUtil` + 4 个 `@Scheduled` | 定时任务 | 超时订单处理、销量榜刷新、秒杀库存回补 |
| `RedisListenerConfiguration` | 配置 | 订阅 `notify:channel`，把消息推给本节点 WebSocket 会话 |
| `GlobalExceptionHandler` | 全局 | 统一异常响应；业务异常记 error、限流记 warn |

---

## 四、核心业务流程

### 4.1 下单主链路（含幂等）

```mermaid
sequenceDiagram
    participant U as 小程序
    participant C as OrderController
    participant A as IdempotentAspect
    participant S as OrderService
    participant DB as MySQL

    U->>C: GET /user/order/idempotentToken
    C-->>U: 返回一次性 token（Redis 存 30 分钟）
    U->>C: POST /user/order/submit（header: idempotent-token）
    C->>A: 进入切面
    A->>A: DEL order:idempotent:{userId}:{token}
    alt DEL 返回 1（首次）
        A->>S: 放行
        S->>DB: 写 orders + order_detail（唯一索引兜底）
        S-->>U: 下单成功
    else DEL 返回 0（重复提交）
        A-->>U: 抛出 RepeatSubmitException，拦截请求
    end
    Note over A,S: 业务失败时把 token 还回 Redis，允许用户重试
```

**关键取舍**：幂等校验只用一次 `DEL`——它的返回值本身就表达「刚才在不在」，天然原子；若先 `GET` 再 `DEL`，
两个并发请求可能同时 `GET` 到 `true`，双双放行。数据库侧再用 `uk_user_idempotent(user_id, idempotent_token)` 兜底。

### 4.2 秒杀下单（全项目技术密度最高的一条链路）

```mermaid
flowchart TD
    A[用户点秒杀] --> B[Redisson 加锁<br/>lock:seckill:活动:菜品:用户]
    B --> C[执行 Lua 脚本<br/>六步原子]
    C --> C1[判活动时间]
    C1 --> C2[判 Redis 库存]
    C2 --> C3[判是否已下单]
    C3 --> C4[扣库存]
    C4 --> C5[记录用户到 Set]
    C5 --> C6[XADD 投递到 Stream]
    C6 --> D{投递成功?}
    D -->|是| E[立即返回<br/>下单请求受理]
    D -->|否| F[抛异常<br/>锁释放、库存不扣]
    C6 --> G[消费线程<br/>非阻塞读 + 200ms 轮询]
    G --> H[写库：orders + order_detail]
    H -->|失败| I[整批 rollbackRedis<br/>库存还回去]
    H -->|成功| J[等待支付]
    J --> K[每分钟扫超时未支付单<br/>回补 Redis 库存]
```

**四层防护，每层都有明确理由**：

1. **Lua 脚本**把「判库存 → 扣库存 → 记用户 → 投递」压成一个原子操作，杜绝超卖；
   投递也放在脚本里，是为了让**扣库存与投递同生共死**（否则扣了库存却没进队列，库存就永久丢了）。
   > ⚠️ 脚本内禁用 `TIME` / `RANDOMKEY` 这类非确定性命令——Redis 规定非确定性命令之后不允许再写命令，
   > 违反会直接 500 全挂。当前时间由 Java 传参进来。
2. **Redisson 锁**兜住「跑脚本 + 投递」整段。锁必须包住事务边界，所以这里**不用 `@Transactional`**，
   改用 `TransactionTemplate` + `finally` 解锁。
3. **Redis Stream** 取代内存阻塞队列，让下单请求与落库解耦；消费端**不用 `BLOCK` 阻塞读**
   （会独占 Lettuce 共享连接），改非阻塞 + 200ms 轮询。
4. **超时回补任务**每分钟扫「已扣库存但 15 分钟未支付」的订单，取消订单并把库存还回 Redis。
   > ⚠️ 普通超时订单任务必须排除秒杀单（`.isNull(seckillActivityId)`），否则它会把秒杀单先改成"已取消"，
   > 秒杀任务再也捞不到，那份库存就被永久占死。

### 4.3 签到与积分兑换

```mermaid
flowchart LR
    A[POST /user/sign] --> B[SETBIT sign:userId:yyyyMM<br/>offset = 今天-1]
    B --> C{SETBIT 返回旧值?}
    C -->|false 今天首次| D[逐天往前 GETBIT<br/>数出连续天数]
    D --> E[发积分：基础 +1<br/>命中 3/7/15/30 天额外 +2/5/10/20]
    E --> F[写 user_points 流水 + 更新 user.points]
    C -->|true 已签过| G[拒绝重复签到]
    H[POST /user/sign/exchange/giftId] --> I[扣奖励库存]
    I --> J[扣用户积分]
    J --> K{奖励类型}
    K -->|券| L[复用领券逻辑<br/>直接发到账户]
    K -->|礼品/菜品| M[写待发放记录<br/>线下核销]
```

- **签到幂等靠 `SETBIT` 的返回值**——它返回该位「旧值」，只有返回 `false`（今天首次）的请求才发分，
  并发双击也只有一个发成功。
- **连续天数中断判断**：从「今天（已签）/ 昨天（未签）」开始逐天往前查 BitMap，遇到第一个未签到的那天就断。
  跨月无需特殊分支——`LocalDate.minusDays(1)` 从 1 号往前一步自然落到上月最后一天，Key 也跟着换。
- **兑换全程事务**：扣库存、扣积分都是**条件更新**（`stock > 0` / `points >= ?`），影响 0 行就直接抛异常回滚，
  天然防超兑与超扣。

### 4.4 商家端实时提醒（集群可用）

```mermaid
flowchart LR
    A[下单/催单业务] --> B[NotifyService.sendToAllClient]
    B --> C[PUBLISH notify:channel]
    C --> D[节点 A 监听器]
    C --> E[节点 B 监听器]
    D --> F[推 A 节点自己的 WebSocket 会话]
    E --> G[推 B 节点自己的 WebSocket 会话]
```

**为什么要绕这一圈**：单机时业务代码直接调 `WebSocketServer` 就能推送到浏览器，但**集群下就丢了**——
消息只在产生它的那个节点上推送，连到别的节点的商家收不到。

改造后业务侧**只往 Redis 频道发消息**，每个节点各自订阅、收到后推自己维护的会话集合。
于是：单机行为与改造前完全一致，加机器也不用改代码。

### 4.5 报表与列表的读路径

| 手段 | 适用场景 | 做法 |
|---|---|---|
| 旁路缓存（`CacheClient`） | 分类/菜品/套餐 | 带**空值缓存**防穿透、**互斥锁**防击穿、**TTL 随机抖动**防雪崩 |
| 结果缓存 | 报表按日期区间统计 | `report:cache:{biz}:{begin}:{end}`，TTL 5 分钟 |
| 联合索引 | 报表聚合与 join | `orders(status, order_time)`、`order_detail(order_id)` |
| 游标分页 | 用户历史订单 | 用 `lastId` 定位，替代 `LIMIT offset` |

> **索引列顺序为什么是 `(status, order_time)` 而不是方案里写的 `(order_time, status)`**：
> 报表条件是「status 等值 + order_time 范围」，**等值列放最左**才能直接定位到目标行段；
> 反过来先按时间扫一遍再逐行过滤 status 等于白扫。

> **游标为什么只让前端传 `lastId`、不让传时间**：接口返回的时间格式只到**分钟**（`yyyy-MM-dd HH:mm`），
> 拿回来当游标会和库里的**秒级**时间错位（`09:52` < `09:52:20` 匹配不上），翻页直接断掉。
> 改由后端用 `lastId` 反查 `order_time` 一起比较，问题消失，前端也更省事。

---

## 五、近期改进与新增功能

围绕 5 个阶段推进，每个阶段解决一类明确问题。

### 阶段 A：基建加固

| 改进 | 解决的问题 |
|---|---|
| Redis 常量与序列化配置统一 | Key 前缀散落各处、序列化格式不一致导致缓存读不出来 |
| 缓存逻辑从 Controller 下沉到 Service | 控制器里堆缓存代码，复用性差、事务边界混乱 |
| 封装 `CacheClient` | **穿透/击穿/雪崩**三类问题集中处理，业务侧只写一行调用 |
| 菜品缓存 TTL 随机抖动 | 大量 Key 同时过期引发雪崩 |
| 套餐/分类缓存 + 启动预热 | 首屏慢；重启后第一批请求集中打到数据库 |
| 缓存清理统一封装 | 硬编码 Key 容易漏清、清错 |
| `RedisIdWorker` 分布式 ID | 订单号等业务 ID 避免自增泄露与并发冲突 |

### 阶段 B：登录与会话

| 改进 | 解决的问题 |
|---|---|
| 用户端 Redis + Token 登录 | JWT 无状态带来的「无法主动失效」 |
| 双拦截器 + Token 自动续期 | 用户用着用着突然掉登录 |
| 员工端会话托管 + 强制登出 | 改密码/离职后旧令牌仍然有效（安全隐患） |

**核心变化**：令牌只负责「生成」，校验完全走 Redis 会话。因此获得了三个 JWT 给不了的能力——
**续期**（访问即续）、**登出**（删 Key 即失效）、**踢下线**（按用户维度批量删令牌）。

### 阶段 C：营销与秒杀

| 改进 | 解决的问题 |
|---|---|
| 优惠券模板与领券模块 | 缺少营销抓手；领券接口本身也需要防超发 |
| 秒杀活动表 + 库存预热 | 秒杀时临时读库，数据库直接被打穿 |
| **Lua 脚本原子扣减 + 一人一单** | 超卖与重复下单 |
| **Redisson 分布式锁**替代本地锁 | 多实例下本地锁形同虚设 |
| 秒杀**异步下单**（阻塞队列削峰） | 同步落库导致响应慢、TPS 上不去 |
| 阻塞队列**升级为 Redis Stream** | 内存队列重启即丢、无消费确认、无法多实例消费 |
| 秒杀订单超时自动回补库存 | 下单未支付导致库存长期被占 |
| 下单接口**幂等与防重复提交** | 用户手抖双击/网络重试产生重复订单 |

### 阶段 D：社交化与增长

| 新增功能 | 关键实现 |
|---|---|
| **菜品点赞/取消点赞** | Redis Set，用集合原生命令天然幂等；支持批量查询状态 |
| **人气/销量排行榜** | ZSet；人气用点赞时间戳做 score 支持「日/周/总」滑动窗口，销量由定时任务聚合 |
| **订单评价与晒单广场** | 一单一评、**按菜品评分**、评价点赞；提交时校验菜品确实属于该订单（防越权刷差评） |
| **每日签到与积分兑换** | BitMap 存签到日历，里程碑额外加分；积分可兑换礼品/优惠券/菜品三类奖励 |
| **运营 UV/PV 统计与看板** | HyperLogLog 做 UV 去重，INCR 做 PV，埋点拦截器全程静默不影响业务 |

> 阶段 D 中 **Step 22（关注店铺）因当前仅有一个店铺而跳过**；**Step 24（门店 GEO 与附近门店）尚未实现**。

### 阶段 E：架构与稳定性

| 改进 | 解决的问题 |
|---|---|
| 定时任务加 **Redisson 分布式锁** | 多实例下 `@Scheduled` 每个节点都会触发，任务被重复执行 |
| **WebSocket 消息 Redis 广播改造** | 集群下只有产生消息的那个节点能推到自己的客户端 |
| **接口限流注解 + AOP** | 登录被暴力破解、下单/领券被脚本刷 |
| **报表与查询索引优化** | 报表全表扫、`order_detail` 缺 join 索引、深分页慢 |
| **敏感配置外置 + 容器化** | 明文密钥入库；缺少可复现的部署方式与文档 |

**其中两个「验证时才发现」的真实问题**（值得单独说）：

1. **定时任务的锁，「跑完就 unlock」是无效的**。实测两个实例相隔 7ms 触发同一任务，先到的实例
   **5ms 就跑完并释放了锁**，后到的实例此时抢锁自然成功 → **两个实例各执行了一遍，锁等于白加**。
   解法是**锁按任务周期持有**：不主动解锁，让锁的租期覆盖整个周期（每分钟任务 55s、每 5 分钟任务 280s），
   同一周期的第二个实例必定抢不到，而下个周期开始时锁已自动过期，不影响正常执行。
2. **令牌桶 ≠ 固定窗口计数器**。最初按「打 8 次就该前 5 放行、后 3 全拦」写断言，实测却是
   `[放行×5, 限流, 放行, 限流]`——第 7 次放行是因为**请求间隔里令牌匀速补了回来**，这正是令牌桶该有的行为。
   因此令牌桶的验证必须**并发打一批**（让令牌来不及补充），看放行数是否被压在 qps 附近。

---

## 六、项目结构

```
sky-take-out
├── sky-common/                     # 通用层（不含业务）
│   └── src/main/java/com/sky/
│       ├── constant/               # 常量：RedisConstant(全部 Key 前缀与 TTL)、MessageConstant、各类业务常量
│       ├── utils/                  # CacheClient(缓存三防)、RedisIdWorker、JwtUtil、LocalFileUtil、
│       │                           #   SimpleRedisLock(自研锁对照实现)
│       ├── exception/              # 业务异常体系（均继承 BaseException）
│       ├── context/BaseContext     # 当前登录用户，ThreadLocal 承载
│       └── result/                 # 统一响应 Result / PageResult
│
├── sky-pojo/                       # 数据模型层
│   └── src/main/java/com/sky/{entity,dto,vo}   # 20 实体 / 30 DTO / 33 VO
│
├── sky-server/                     # 应用层
│   ├── src/main/java/com/sky/
│   │   ├── controller/{admin,user,notify}  # 29 个控制器、113 个接口，按端分包
│   │   ├── service/(+impl)                # 19 个业务服务
│   │   ├── mapper/                        # 20 个 MyBatis-Plus Mapper
│   │   ├── interceptor/                   # 会话刷新 / 登录校验 / 访问埋点
│   │   ├── aspect/                        # 幂等、限流、公共字段填充
│   │   ├── annotation/                    # @Idempotent、@RateLimit、@AutoFill
│   │   ├── task/                          # 定时任务 + TaskLockUtil
│   │   ├── websocket/                     # WebSocketServer
│   │   ├── config/                        # Redis/Redisson/WebSocket/WebMvc/本地文件/OSS/消息监听
│   │   └── handler/                       # 全局异常处理、MyBatis-Plus 字段自动填充
│   └── src/main/resources/
│       ├── application.yml                # 公共配置（不含任何密钥）
│       ├── application-dev.yml            # 本地开发（已加入 .gitignore，不入库）
│       ├── application-dev.yml.example    # 上面那个的模板
│       ├── application-prod.yml           # 生产：核心项全部走环境变量、无默认值
│       ├── lua/seckill.lua                # 秒杀：库存原子扣减 + 一人一单 + 投递
│       ├── lua/rateLimit.lua              # 限流：令牌桶
│       ├── mapper/                        # 14 个 MyBatis XML（只留复杂查询）
│       └── template/                      # 报表导出模板
│
├── docs/
│   ├── sql/                               # 建表与索引脚本（docker-compose 首启自动执行）
│   │   ├── coupon.sql  seckill.sql  review.sql
│   │   ├── order_idempotent.sql  sign.sql
│   │   └── index_optimize.sql             # 索引优化（Step 29）
│   └── 外卖交易底座×社区运营模块_功能扩展与优化分步骤方案.md   # 改造方案（Step 01–30）
│
├── nginx/                                 # Nginx 配置与前端产物挂载目录
├── uploads/                               # 本地上传的图片（菜品图等）
├── Dockerfile
├── docker-compose.yml
├── .env.example
└── README.md
```

---

## 七、运行与部署

### 7.1 前置依赖

- JDK 8、Maven 3.6+
- MySQL 8.0（建库 `sky_take_out`）
- **Redis 5.0+**（秒杀用了 Stream）
- 可选：Docker / Docker Compose（一键部署）

### 7.2 方式一：本地运行

```bash
# 1. 初始化数据库：依次执行 docs/sql 下的 6 个脚本（顺序无关，且都是幂等脚本，可重复执行）
mysql -uroot -p sky_take_out < docs/sql/coupon.sql
# ... 依次执行 seckill.sql / review.sql / order_idempotent.sql / sign.sql / index_optimize.sql

# 2. 复制配置模板（默认值已能跑本地环境；要接真实第三方再填）
cp sky-server/src/main/resources/application-dev.yml.example \
   sky-server/src/main/resources/application-dev.yml

# 3. 打包并启动
mvn -q -DskipTests install
java -jar sky-server/target/sky-server-1.0-SNAPSHOT.jar --server.port=8080
# 或在 IDEA 中直接运行 SkyApplication
```

- 接口文档：<http://localhost:8080/doc.html>（Knife4j）
- 默认端口 8080；若环境变量里存在 `SERVER_PORT`，会覆盖配置里的默认值，需要固定端口就**显式传 `--server.port`**

### 7.3 方式二：Docker 一键启动（推荐用于验收/演示）

```bash
cp .env.example .env          # 改掉里面的两个 JWT 密钥（openssl rand -base64 32）
docker compose up -d          # 起 MySQL + Redis + 后端 + Nginx
docker compose ps             # 等 healthy
```

起来之后：

| 入口 | 地址 |
|---|---|
| 管理端前端 | <http://localhost>（需先把前端产物放进 `nginx/html/`，目录为空时只返回 404） |
| 后端接口 | <http://localhost:8080> |
| MySQL / Redis | 分别映射到宿主机 3306 / 6379 |

```bash
docker compose logs -f app    # 看后端日志
docker compose down           # 停掉（数据卷保留）
docker compose down -v        # 连数据卷一起删（会清空数据库！）
```

### 7.4 配套前端

| 端 | 仓库/目录 | 技术栈 |
|---|---|---|
| 管理端后台 | `qianduancode/project-sky-admin-vue-ts`（独立仓库） | Vue 2.6 + Vue CLI 3 + Element UI，部署到 Nginx，`/api/` 反代到后端 |
| 用户端小程序 | `weixincode/mp-weixin`（uniapp 源码 + 微信开发者工具编译产物） | uniapp，微信开发者工具打开，需勾选「不校验合法域名」 |

### 7.5 环境变量清单

生产环境（`SPRING_PROFILES_ACTIVE=prod`）从环境变量读取，`docker-compose.yml` 已代为注入。

**必填** —— 不配会启动失败（这是故意的，避免出现「忘了改示例密钥」的生产事故）：

| 变量 | 说明 |
|---|---|
| `MYSQL_HOST` / `MYSQL_PORT` / `MYSQL_DATABASE` / `MYSQL_USERNAME` / `MYSQL_PASSWORD` | 数据库连接 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | Redis 连接（`REDIS_DATABASE` 默认 0） |
| `SKY_JWT_ADMIN_SECRET` / `SKY_JWT_USER_SECRET` | JWT 签名密钥，**务必用随机长字符串** |

**可选** —— 不配也能启动，只是对应功能不可用：

| 变量 | 说明 |
|---|---|
| `OSS_ENDPOINT` / `OSS_ACCESS_KEY_ID` / `OSS_ACCESS_KEY_SECRET` / `OSS_BUCKET_NAME` | 阿里云 OSS（当前图片存本地磁盘） |
| `WECHAT_APPID` / `WECHAT_SECRET` / `WECHAT_MCHID` / `WECHAT_API_V3_KEY` 等 | 微信支付（当前走模拟支付） |
| `LOCAL_FILE_BASE_DIR` / `LOCAL_FILE_URL_PREFIX` | 图片存储目录与访问前缀 |
| `BAIDU_MAP_AK` | 百度地图（当前未接入附近门店） |
