-- ============================================================
-- Step 12 秒杀模块建表脚本
-- 包含：秒杀活动表 seckill_activity、秒杀菜品表 seckill_dish
-- ============================================================

-- ----------------------------
-- 秒杀活动表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `seckill_activity` (
  `id`          bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`        varchar(64)  NOT NULL COMMENT '活动名称',
  `begin_time`  datetime     NOT NULL COMMENT '秒杀开始时间',
  `end_time`    datetime     NOT NULL COMMENT '秒杀结束时间',
  -- 未发布的活动不预热库存、C 端也看不到；发布动作才会把库存写进 Redis
  `status`      tinyint      NOT NULL DEFAULT 0 COMMENT '状态 0未发布 1已发布',
  `description` varchar(255) DEFAULT NULL COMMENT '活动说明',
  `create_time` datetime     DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime     DEFAULT NULL COMMENT '更新时间',
  `create_user` bigint       DEFAULT NULL COMMENT '创建人',
  `update_user` bigint       DEFAULT NULL COMMENT '修改人',
  PRIMARY KEY (`id`),
  KEY `idx_status_time` (`status`, `begin_time`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀活动';

-- ----------------------------
-- 秒杀菜品表（活动明细）
-- ----------------------------
CREATE TABLE IF NOT EXISTS `seckill_dish` (
  `id`            bigint        NOT NULL AUTO_INCREMENT COMMENT '主键',
  `activity_id`   bigint        NOT NULL COMMENT '秒杀活动id',
  `dish_id`       bigint        NOT NULL COMMENT '菜品id',
  `seckill_price` decimal(10,2) NOT NULL COMMENT '秒杀价',
  `seckill_stock` int           NOT NULL COMMENT '秒杀库存',
  `sold`          int           NOT NULL DEFAULT 0 COMMENT '已售数量',
  `create_time`   datetime      DEFAULT NULL COMMENT '创建时间',
  `update_time`   datetime      DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`),
  -- 同一个活动里同一道菜只能配置一次
  UNIQUE KEY `uk_activity_dish` (`activity_id`, `dish_id`),
  KEY `idx_activity` (`activity_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='秒杀活动菜品';

-- ----------------------------
-- 演示数据：一个未发布的午后特惠活动，含两道菜
-- 验证时调用发布接口，即可看到库存被预热到 seckill:stock:{activityId}
-- 下面几条都带 NOT EXISTS 判断，脚本可以重复执行而不会插出重复数据
-- ----------------------------
INSERT INTO `seckill_activity` (`name`, `begin_time`, `end_time`, `status`, `description`, `create_time`, `update_time`)
SELECT '午后饮料特惠', DATE_ADD(NOW(), INTERVAL -10 MINUTE), DATE_ADD(NOW(), INTERVAL 7 DAY), 0,
       '指定饮料限时秒杀，售完为止', NOW(), NOW()
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `seckill_activity` WHERE `name` = '午后饮料特惠');

INSERT INTO `seckill_dish` (`activity_id`, `dish_id`, `seckill_price`, `seckill_stock`, `sold`, `create_time`, `update_time`)
SELECT a.id, 47, 2.00, 50, 0, NOW(), NOW()
FROM `seckill_activity` a
WHERE a.name = '午后饮料特惠'
  AND NOT EXISTS (SELECT 1 FROM `seckill_dish` d WHERE d.activity_id = a.id AND d.dish_id = 47);

INSERT INTO `seckill_dish` (`activity_id`, `dish_id`, `seckill_price`, `seckill_stock`, `sold`, `create_time`, `update_time`)
SELECT a.id, 77, 1.50, 30, 0, NOW(), NOW()
FROM `seckill_activity` a
WHERE a.name = '午后饮料特惠'
  AND NOT EXISTS (SELECT 1 FROM `seckill_dish` d WHERE d.activity_id = a.id AND d.dish_id = 77);

-- ============================================================
-- Step 13：订单表加一个秒杀活动标记
-- 秒杀订单落库时会写上活动id，订单超时未支付时可以靠它把秒杀库存补回去
-- 注意：这条只需要执行一次，重复执行会提示 Duplicate column name，忽略即可
-- ============================================================
ALTER TABLE `orders`
  ADD COLUMN `seckill_activity_id` bigint DEFAULT NULL COMMENT '秒杀活动id，非秒杀订单为NULL';
