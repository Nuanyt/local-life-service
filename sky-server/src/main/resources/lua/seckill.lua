--[[
  秒杀下单的核心校验与扣减脚本

  把「判断活动时间 → 判断库存 → 判断用户是否已下单 → 扣减库存 → 记下下单用户 → 投递订单消息」
  这六步放在一个 Lua 脚本里执行，Redis 会保证整段逻辑的原子性，
  不会出现「两个请求都读到库存 1、都扣成功」这类并发问题。

  KEYS[1] = 库存 Hash，形如 seckill:stock:{活动id}，field 是菜品id，value 是剩余库存
  KEYS[2] = 下单用户 Set，形如 seckill:order:{活动id}:{菜品id}，成员是 userId
  KEYS[3] = 订单消息流，形如 seckill:stream:orders

  ARGV[1] = 菜品id
  ARGV[2] = 用户id
  ARGV[3] = 活动结束时间的时间戳（秒）
  ARGV[4] = 当前时间戳（秒），由 Java 侧传入
  ARGV[5] 及之后 = 订单消息的 field/value 对，原样写进 Stream

  返回值：0 抢购成功
          1 库存不足
          2 该用户已经下过单（一人一单）
          3 库存没有预热（活动未发布或已过期清理）
          4 活动已经结束

  为什么把投递消息也放进脚本：
  扣库存和投递消息必须同生共死。先在 Java 里扣库存、再单独 XADD，
  中间进程一挂，库存扣了却没有订单，这份库存就永远卖不出去；
  反过来先 XADD 再扣库存，又会出现没扣库存的脏订单。
  放进同一个脚本里，Redis 一次性执行完，不存在中间状态。

  注意：当前时间必须由调用方传进来，脚本里不能用 redis.call('TIME')。
  TIME 是非确定性命令，Redis 不允许在它之后执行写命令（会报
  "Write commands not allowed after non deterministic commands"），
  因为写命令要同步到 AOF 和从库，非确定性会让主从数据不一致。
--]]

-- 1、判断活动时间
local now = tonumber(ARGV[4])
if now > tonumber(ARGV[3]) then
    return 4
end

-- 2、判断库存
local stock = redis.call('HGET', KEYS[1], ARGV[1])
if not stock then
    return 3
end
if tonumber(stock) <= 0 then
    return 1
end

-- 3、判断当前用户是否已经下过单（Set 成员校验，天然幂等）
if redis.call('SISMEMBER', KEYS[2], ARGV[2]) == 1 then
    return 2
end

-- 4、扣减库存
redis.call('HINCRBY', KEYS[1], ARGV[1], -1)

-- 5、把这个用户记进已下单集合
redis.call('SADD', KEYS[2], ARGV[2])

-- 6、把订单消息投进 Stream，落库交给消费线程慢慢做
--    MAXLEN ~ 100000：流只用来暂存待落库的消息，消费完就 ACK 掉了，
--    留最近 10 万条足够兜住消费线程挂掉的情况，同时不让流无限增长
redis.call('XADD', KEYS[3], 'MAXLEN', '~', 100000, '*', unpack(ARGV, 5))

return 0
