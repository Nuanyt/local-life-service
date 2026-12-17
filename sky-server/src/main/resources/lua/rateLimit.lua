-- 令牌桶限流
-- KEYS[1]：限流 Key（Hash，字段 tokens = 剩余令牌数，time = 上次补充时间）
-- ARGV[1]：桶容量 capacity
-- ARGV[2]：每秒补充的令牌数 rate
-- ARGV[3]：当前时间戳（毫秒）—— 由 Java 传入，脚本里刻意不用 TIME
-- ARGV[4]：本次请求需要的令牌数
-- 返回：1 放行 / 0 被限流
--
-- 为什么整段要写在 Lua 里：取令牌、判断够不够、扣令牌必须是原子的。
-- 拆成「Java 先读再写」的话，两个并发请求会读到同样的剩余令牌，双双判断通过、双双扣减，
-- 令牌数就被扣穿了，限流也就形同虚设。

local key = KEYS[1]
local capacity = tonumber(ARGV[1])
local rate = tonumber(ARGV[2])
local now = tonumber(ARGV[3])
local requested = tonumber(ARGV[4])

-- 取出桶状态；Key 不存在时 hmget 返回 {false, false}，tonumber 之后是 nil
local bucket = redis.call('hmget', key, 'tokens', 'time')
local tokens = tonumber(bucket[1])
local lastTime = tonumber(bucket[2])

if tokens == nil then
    -- 新建的桶是满的：允许一次性突发到 qps 个请求
    tokens = capacity
    lastTime = now
end

-- 按流逝的时间补充令牌，但不超过容量
local elapsed = math.max(0, now - lastTime)
tokens = math.min(capacity, tokens + elapsed / 1000 * rate)

local allowed = 0
if tokens >= requested then
    tokens = tokens - requested
    allowed = 1
end

redis.call('hset', key, 'tokens', tokens, 'time', now)
-- 多久没请求就可以把这个桶删掉：装满一桶所需的秒数，再加 1 秒缓冲
redis.call('expire', key, math.ceil(capacity / rate) + 1)

return allowed
