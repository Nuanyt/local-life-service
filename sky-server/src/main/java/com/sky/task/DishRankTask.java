package com.sky.task;

import com.sky.service.DishRankService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.Date;

/**
 * 销量榜同步任务
 * <p>
 * 为什么销量要走定时任务，而不是像人气榜那样查询时现算：
 * 销量得对 order / order_detail 做 group by 聚合，一道菜一道菜地扫订单明细，
 * 而榜单是典型的「读多写少」——每个用户点开榜单都要算一遍就太亏了。
 * 所以定时算一次写进 ZSet，之后所有请求都是 O(logN) 的 ZREVRANGE
 * <p>
 * 代价是数据有延迟（最长一个同步周期），对榜单这种场景完全可以接受
 */
@Component
@Slf4j
public class DishRankTask {

    @Autowired
    private DishRankService dishRankService;

    /**
     * 服务启动先同步一次
     * <p>
     * 不加这一步的话，刚重启完要等一个同步周期（5 分钟）销量榜才不是空的。
     * 失败只记日志、不能让启动挂掉：榜单纯粹是展示功能，起不来也不该影响点餐
     */
    @PostConstruct
    public void initSalesRank() {
        try {
            int count = dishRankService.syncSalesRank();
            log.info("启动时同步销量榜完成，共写入 {} 条", count);
        } catch (Exception e) {
            log.error("启动时同步销量榜失败，稍后由定时任务重试", e);
        }
    }

    /**
     * 每 5 分钟同步一次销量榜（day / week / all 三个口径一起重算）
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void syncSalesRank() {
        log.info("同步销量榜：{}", new Date());
        try {
            int count = dishRankService.syncSalesRank();
            log.info("同步销量榜完成，共写入 {} 条", count);
        } catch (Exception e) {
            //同步失败保留上一版榜单，总比把榜单清空强（service 里也是算完才覆盖）
            log.error("同步销量榜失败，保留上一版数据", e);
        }
    }
}
