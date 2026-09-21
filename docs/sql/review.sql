-- ============================================================
-- Step 21 订单评价与晒单：review（评价表）、review_like（评价点赞表）
-- 本脚本只需要执行一次
-- ============================================================

-- ----------------------------
-- 1、评价表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `review` (
  `id`          bigint        NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id`    bigint        NOT NULL COMMENT '订单id',
  `user_id`     bigint        NOT NULL COMMENT '评价人（用户id）',
  `score`       tinyint       NOT NULL COMMENT '评分 1~5',
  `content`     varchar(500)  DEFAULT NULL COMMENT '评价内容',
  -- 晒单图片，多张用逗号分隔。图片本身就是 /uploads/ 下的 URL，不含逗号，拼起来没有歧义
  `images`      varchar(1000) DEFAULT NULL COMMENT '晒单图片URL，多张逗号分隔',
  `status`      tinyint       NOT NULL DEFAULT 1 COMMENT '状态 1正常 0已隐藏（管理端下架用）',
  `create_time` datetime      DEFAULT NULL COMMENT '创建时间',
  `update_time` datetime      DEFAULT NULL COMMENT '更新时间',
  `create_user` bigint        DEFAULT NULL COMMENT '创建人',
  `update_user` bigint        DEFAULT NULL COMMENT '修改人',
  PRIMARY KEY (`id`),
  -- 「一个订单只能评价一次」的兜底：代码里会先查一次，但并发下两次都能查到"没评过"，
  -- 所以最终要靠这个唯一索引把后到的那条插入顶回去
  UNIQUE KEY `uk_order` (`order_id`),
  KEY `idx_user_time` (`user_id`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单评价（晒单）';

-- ----------------------------
-- 2、评价点赞表
-- ----------------------------
CREATE TABLE IF NOT EXISTS `review_like` (
  `id`          bigint   NOT NULL AUTO_INCREMENT COMMENT '主键',
  `review_id`   bigint   NOT NULL COMMENT '被点赞的评价id',
  `user_id`     bigint   NOT NULL COMMENT '点赞人（用户id）',
  `create_time` datetime DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  -- 一个人对一条评价只能赞一次，重复点赞由唯一索引直接挡掉（幂等靠数据库兜底）
  UNIQUE KEY `uk_review_user` (`review_id`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价点赞';
