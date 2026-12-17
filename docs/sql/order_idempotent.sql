-- ============================================================
-- Step 18 下单接口幂等：orders 表加幂等 token 列 + 唯一索引
-- 本脚本只需要执行一次
-- ============================================================

-- ----------------------------
-- 1、加幂等 token 列
--    普通下单时写入用户申领到的 token；秒杀下单没有 token，留 NULL
-- ----------------------------
ALTER TABLE `orders`
  ADD COLUMN `idempotent_token` varchar(64) DEFAULT NULL COMMENT '下单幂等token，防重复提交' AFTER `seckill_activity_id`;

-- ----------------------------
-- 2、加唯一索引兜底
--    Redis 那层没拦住时（token 过期、Redis 抖动），由它把重复的那一单顶回去。
--    MySQL 的唯一索引允许多行同时为 NULL，所以秒杀订单（token 为 NULL）之间不会互相冲突
-- ----------------------------
ALTER TABLE `orders`
  ADD UNIQUE KEY `uk_user_idempotent` (`user_id`, `idempotent_token`);
