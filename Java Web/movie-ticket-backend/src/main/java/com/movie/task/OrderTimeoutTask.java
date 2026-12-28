package com.movie.task;

import com.movie.mapper.ScheduleMapper;
import com.movie.mapper.ScheduleSeatMapper;
import com.movie.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时任务：释放超时锁座、取消超时未支付订单、推进场次状态
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderTimeoutTask {

    private final ScheduleSeatMapper scheduleSeatMapper;
    private final OrderService orderService;
    private final ScheduleMapper scheduleMapper;

    @Scheduled(fixedDelay = 60000, initialDelay = 10000)
    public void releaseExpiredLocks() {
        int released = scheduleSeatMapper.releaseExpiredLocks();
        if (released > 0) {
            log.info("已释放超时临时锁座: {} 个", released);
        }
    }

    @Scheduled(fixedDelay = 60000, initialDelay = 15000)
    public void cancelExpiredOrders() {
        int cancelled = orderService.cancelExpiredOrders();
        if (cancelled > 0) {
            log.info("已取消超时未支付订单: {} 笔", cancelled);
        }
    }

    @Scheduled(fixedDelay = 300000, initialDelay = 20000)
    public void refreshScheduleStatus() {
        int ended = scheduleMapper.finishEndedSchedules();
        int started = scheduleMapper.markStartedSchedules();
        if (ended > 0 || started > 0) {
            log.info("场次状态更新: 已开场 {} 个, 已结束 {} 个", started, ended);
        }
    }
}
