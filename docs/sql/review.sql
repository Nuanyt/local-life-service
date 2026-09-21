-- ============================================================
-- Step 21 订单评价与晒单：review（订单评价）、review_dish（菜品评分明细）、review_like（评价点赞）
-- 本脚本只需要执行一次。
--
-- ⚠️ 如果你执行过「只有 review/review_like 两表、且 review 上还有 score 列」的旧版脚本，
--    先执行下面两行再跑本脚本（旧版没有 review_dish，评分是打在整单上的）：
--      ALTER TABLE `review` DROP COLUMN `score`;
--      DROP TABLE IF EXISTS `review_dish`;
-- ============================================================

-- ----------------------------
-- 1、订单评价表
--    注意这里**不再有 score**：评分是打在菜品上的，看下面的 review_dish
-- ----------------------------
CREATE TABLE IF NOT EXISTS `review` (
  `id`          bigint        NOT NULL AUTO_INCREMENT COMMENT '主键',
  `order_id`    bigint        NOT NULL COMMENT '订单id',
  `user_id`     bigint        NOT NULL COMMENT '评价人（用户id）',
  `content`     varchar(500)  DEFAULT NULL COMMENT '整单评价内容（可选）',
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单评价';

-- ----------------------------
-- 2、菜品评分明细表
--    用户只给「选了的那几道菜」打分，没选的菜在这里没有记录 —— 也就自然"不参与评分"，
--    不需要额外用一个字段去标记"未参与"，没有记录就是没参与
-- ----------------------------
CREATE TABLE IF NOT EXISTS `review_dish` (
  `id`          bigint       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `review_id`   bigint       NOT NULL COMMENT '所属的订单评价id',
  `order_id`    bigint       NOT NULL COMMENT '订单id（冗余，便于直接按订单查）',
  `dish_id`     bigint       NOT NULL COMMENT '菜品id',
  -- 冗余菜品名称与份数：菜品以后改名或被删掉，历史评价也要能原样显示当时的名字
  `dish_name`   varchar(64)  NOT NULL COMMENT '菜品名称（下单时的名称）',
  `dish_number` int          NOT NULL DEFAULT 1 COMMENT '这一单点了几份',
  `score`       tinyint      NOT NULL COMMENT '这个菜的评分 1~5',
  `content`     varchar(500) DEFAULT NULL COMMENT '针对这个菜的评价（可选）',
  `create_time` datetime     DEFAULT NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  -- 同一条评价里同一个菜只能打一次分
  UNIQUE KEY `uk_review_dish` (`review_id`, `dish_id`),
  KEY `idx_dish` (`dish_id`),
  KEY `idx_order` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单评价-菜品评分明细';

-- ----------------------------
-- 3、评价点赞表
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
