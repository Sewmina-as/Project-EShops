package backend.service;

import backend.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Periodically cancels online-payment orders that were not paid within
 * {@code app.orders.unpaid-order-ttl}, returning their reserved stock to the catalog.
 * Runs every {@code app.orders.expiry-check-millis}. Single-instance only: with several instances
 * use a lock (e.g. ShedLock) or a database-driven job so the work is not done twice.
 */
@Component
public class OrderExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(OrderExpiryScheduler.class);

    private final OrderService orderService;
    private final AppProperties props;
    private final Clock clock;

    public OrderExpiryScheduler(OrderService orderService, AppProperties props, Clock clock) {
        this.orderService = orderService;
        this.props = props;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.orders.expiry-check-millis}",
            initialDelayString = "${app.orders.expiry-check-millis}")
    public void cancelExpiredOrders() {
        try {
            Instant cutoff = clock.instant().minus(props.orders().unpaidOrderTtl());
            int cancelled = orderService.expireUnpaid(cutoff);
            if (cancelled > 0) {
                log.info("Cancelled {} unpaid order(s) past the payment deadline", cancelled);
            }
        } catch (RuntimeException e) {
            log.error("Unpaid-order expiry job failed", e); // keep the schedule alive
        }
    }
}
