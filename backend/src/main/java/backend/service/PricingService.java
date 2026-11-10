package backend.service;

import backend.config.AppProperties;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Single source of truth for shipping and totals, used by both the cart preview and order placement
 * so the customer is always charged exactly what the cart showed.
 *
 * <p>Rules: flat shipping fee, free from the configured subtotal; an empty cart has no shipping.
 */
@Service
public class PricingService {

    /** Computed amounts, all with two decimals. */
    public record Totals(BigDecimal subtotal, BigDecimal shippingFee, BigDecimal total) {
    }

    private final BigDecimal shippingFee;
    private final BigDecimal freeShippingThreshold;
    private final String currency;

    public PricingService(AppProperties props) {
        this.shippingFee = props.orders().shippingFee();
        this.freeShippingThreshold = props.orders().freeShippingThreshold();
        this.currency = props.catalog().currency();
    }

    public Totals price(BigDecimal subtotal) {
        BigDecimal sub = subtotal.setScale(2, RoundingMode.HALF_UP);
        boolean free = sub.signum() == 0 || sub.compareTo(freeShippingThreshold) >= 0;
        BigDecimal fee = free ? BigDecimal.ZERO.setScale(2) : shippingFee.setScale(2, RoundingMode.HALF_UP);
        return new Totals(sub, fee, sub.add(fee));
    }

    public String currency() {
        return currency;
    }
}
