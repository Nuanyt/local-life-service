-- ============================================================
-- Step 23 每日签到与积分体系
--   user_points  积分流水（获得/消耗，带变动后余额）
--   points_gift  积分可兑换的奖励配置（礼品 / 折扣券 / 菜品）
--   user_exchange 用户兑换记录（含奖励快照）
-- 另外 user 表加一个 points 字段存当前积分余额
-- 本脚本只需要执行一次。
-- ============================================================

-- 1、user 表加积分余额字段
--    签到 / 兑换都实时改这个字段，流水表只做对账与展示
ALTER TABLE `user` ADD COLUMN `points` INT NOT NULL DEFAULT 0 COMMENT '积分余额';

-- ----------------------------
-- 2、积分流水表
--    type = 1 获得 / 2 消耗；points 恒为正数，含义由 type 决定
--    balance 是这笔变动之后的余额，便于前端直接展示"这条流水后还剩多少"
-- ----------------------------
CREATE TABLE IF NOT EXISTS `user_points` (
  `id`          bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     bigint       NOT NULL COMMENT '用户id',
  `type`        tinyint      NOT NULL COMMENT '类型 1获得 2消耗',
  `points`      int          NOT NULL COMMENT '变动积分（正数）',
  `balance`     int          NOT NULL COMMENT '变动后的余额',
  `source`      varchar(32)  DEFAULT NULL COMMENT '来源：sign签到 / exchange兑换',
  `remark`      varchar(128) DEFAULT NULL COMMENT '备注，如"连续签到7天奖励"',
  `create_time` datetime     DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='积分流水';

-- ----------------------------
-- 3、积分兑换奖励配置表
--    type = 1 小礼品 / 2 折扣券 / 3 菜品
--    target_id 按 type 决定含义：
--      券 -> coupon.id（兑换时直接给用户发这张券）
--      菜品 -> dish.id（兑换时记录待发放，后续线下核销）
--      礼品 -> 置空（实物，走 user_exchange 记录后线下发货）
-- ----------------------------
CREATE TABLE IF NOT EXISTS `points_gift` (
  `id`          bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`        varchar(64)  NOT NULL COMMENT '奖励名称',
  `type`        tinyint      NOT NULL COMMENT '类型 1小礼品 2折扣券 3菜品',
  `points`      int          NOT NULL COMMENT '兑换所需积分',
  `stock`       int          NOT NULL DEFAULT 0 COMMENT '库存，-1 表示不限量',
  `status`      tinyint      NOT NULL DEFAULT 1 COMMENT '状态 1启用 0停用',
  `target_id`   bigint       DEFAULT NULL COMMENT '关联id：券id / 菜品id（礼品为空）',
  `description` varchar(255) DEFAULT NULL COMMENT '说明',
  `create_time` datetime     DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime     DEFAULT NULL COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='积分兑换奖励配置';

-- ----------------------------
-- 4、兑换记录表
--    冗余 name/type/points 快照：奖励以后被下架或改名，历史兑换记录仍能原样显示
--    status = 1 已发放（券类直接发、记录即完成）/ 0 待发放（礼品、菜品待线下核销）
-- ----------------------------
CREATE TABLE IF NOT EXISTS `user_exchange` (
  `id`          bigint      NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id`     bigint      NOT NULL COMMENT '用户id',
  `gift_id`     bigint      NOT NULL COMMENT '兑换的奖励配置id',
  `gift_name`   varchar(64) NOT NULL COMMENT '奖励名称快照',
  `gift_type`   tinyint     NOT NULL COMMENT '奖励类型快照 1礼品 2折扣券 3菜品',
  `points`      int         NOT NULL COMMENT '消耗的积分',
  `target_id`   bigint      DEFAULT NULL COMMENT '发放的券id / 菜品id',
  `status`      tinyint     NOT NULL DEFAULT 0 COMMENT '状态 1已发放 0待发放',
  `create_time` datetime    DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='积分兑换记录';
