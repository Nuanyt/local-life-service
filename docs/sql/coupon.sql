-- ============================================================
-- Step 11 优惠券模块建表脚本
-- 包含：优惠券模板表 coupon、用户优惠券表 user_coupon
-- ============================================================

-- ----------------------------
-- 优惠券模板表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `coupon` (
  `id`              bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`            varchar(64)  NOT NULL COMMENT '优惠券名称',
  `type`            tinyint      NOT NULL COMMENT '类型 1满减券 2折扣券',
  `threshold`       decimal(10,2) NOT NULL DEFAULT 0.00 COMMENT '使用门槛金额，0表示无门槛',
  `discount_amount` decimal(10,2) DEFAULT NULL COMMENT '满减金额，type=1时使用',
  `discount_rate`   decimal(3,2) DEFAULT NULL COMMENT '折扣率，如0.85表示85折，type=2时使用',
  `total`           int          NOT NULL DEFAULT 0 COMMENT '发行总量',
  `stock`           int          NOT NULL DEFAULT 0 COMMENT '剩余数量',
  `start_time`      datetime     DEFAULT NULL COMMENT '可使用开始时间',
  `end_time`        datetime     DEFAULT NULL COMMENT '可使用结束时间',
  `status`          tinyint      NOT NULL DEFAULT 1 COMMENT '状态 0停用 1启用',
  `description`     varchar(255) DEFAULT NULL COMMENT '使用说明',
  `create_time`     datetime     DEFAULT NULL COMMENT '创建时间',
  `update_time`     datetime     DEFAULT NULL COMMENT '更新时间',
  `create_user`     bigint       DEFAULT NULL COMMENT '创建人',
  `update_user`     bigint       DEFAULT NULL COMMENT '修改人',
  PRIMARY KEY (`id`),
  KEY `idx_status_time` (`status`, `start_time`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='优惠券模板';

-- ----------------------------
-- 用户优惠券表（领取记录）
-- ----------------------------
CREATE TABLE IF NOT EXISTS `user_coupon` (
  `id`          bigint   NOT NULL AUTO_INCREMENT COMMENT '主键',
  `coupon_id`   bigint   NOT NULL COMMENT '优惠券模板id',
  `user_id`     bigint   NOT NULL COMMENT '用户id',
  `status`      tinyint  NOT NULL DEFAULT 0 COMMENT '状态 0未使用 1已使用 2已过期',
  `order_id`    bigint   DEFAULT NULL COMMENT '使用的订单id',
  `used_time`   datetime DEFAULT NULL COMMENT '使用时间',
  `create_time` datetime DEFAULT NULL COMMENT '领取时间',
  PRIMARY KEY (`id`),
  -- 一人一券的数据库兜底：Redis 的 SETNX 只是前置拦截，唯一索引才是最后一道防线
  UNIQUE KEY `uk_coupon_user` (`coupon_id`, `user_id`),
  KEY `idx_user_status` (`user_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户优惠券';

-- ----------------------------
-- 演示数据：3 张不同类型的优惠券
-- start_time / end_time 允许为 NULL，表示该侧不限制
-- ----------------------------
INSERT INTO `coupon` (`name`, `type`, `threshold`, `discount_amount`, `discount_rate`, `total`, `stock`,
                      `start_time`, `end_time`, `status`, `description`, `create_time`, `update_time`)
VALUES
('新客立减5元', 1, 20.00, 5.00, NULL, 1000, 1000,
 NOW(), DATE_ADD(NOW(), INTERVAL 30 DAY), 1, '满20元可用，不与其他优惠叠加', NOW(), NOW()),
('满50减12', 1, 50.00, 12.00, NULL, 500, 500,
 NOW(), NULL, 1, '满50元可用，长期有效', NOW(), NOW()),
('全场8.8折', 2, 30.00, NULL, 0.88, 300, 300,
 NOW(), DATE_ADD(NOW(), INTERVAL 7 DAY), 1, '满30元享88折，最高优惠20元', NOW(), NOW());
