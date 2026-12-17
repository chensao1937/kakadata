package com.qanvor.kaka.common.schedule;

import com.qanvor.kaka.modules.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderSchedule {

    private final OrderService orderService;

    /** 每分钟扫描并关闭超时未支付订单 */
    @Scheduled(fixedDelay = 60_000)
    public void closeTimeoutOrders() {
        try {
            int closed = orderService.closeTimeoutOrders();
            if (closed > 0) {
                log.info("超时关单：共关闭 {} 笔未支付订单", closed);
            }
        } catch (Exception e) {
            log.error("超时关单任务执行失败", e);
        }
    }
}
