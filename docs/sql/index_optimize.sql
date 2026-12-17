-- ============================================================
-- Step 29 报表与查询索引优化
--
-- 背景：orders 表原本只有主键和 uk_user_idempotent，order_detail 更是只有主键。
-- 而项目里所有报表查询都是这两种形态：
--   1) 报表聚合：where status = ? and order_time between ? and ?   （sumByMap / countByMap / getSalesTop10 / getDishSales）
--   2) 订单列表：where user_id = ? order by order_time desc        （用户端历史订单 / 管理端订单分页）
--   3) 报表 join：from order_detail od, orders o where od.order_id = o.id
-- 没有索引时，1) 走全表扫描、3) 每查一次都要把 order_detail 整表扫一遍。
--
-- 本脚本可以重复执行：索引已存在时会报 1061 (Duplicate key name)，忽略即可。
-- ============================================================

-- ----------------------------
-- 1、orders：报表聚合索引
--    注意列顺序是 (status, order_time) 而不是 (order_time, status)：
--    报表的条件是「status 等值 + order_time 范围」，把等值列放在最左，
--    能直接用 B+ 树定位到 status=5 的那一段再顺着 order_time 扫，扫描行数最少；
--    反过来先按时间范围扫、再逐行过滤 status，等于白扫一大批行。
--    二级索引末尾隐含主键 id，所以 order by order_time desc, id desc 也能顺着索引走、不用额外排序。
-- ----------------------------
ALTER TABLE `orders` ADD INDEX `idx_status_order_time` (`status`, `order_time`);

-- ----------------------------
-- 2、orders：用户维度订单列表索引
--    用户端「我的订单」固定按 user_id 过滤、order_time 倒序，这个组合索引正好覆盖
-- ----------------------------
ALTER TABLE `orders` ADD INDEX `idx_user_order_time` (`user_id`, `order_time`);

-- ----------------------------
-- 3、order_detail：join 索引（本次收益最大的一条）
--    getSalesTop10 / getDishSales 都是先筛 orders 再 join order_detail，
--    没有这个索引时驱动表每出一行，order_detail 就要全表扫一遍（全表扫描次数 = 订单行数）
-- ----------------------------
ALTER TABLE `order_detail` ADD INDEX `idx_order_id` (`order_id`);
