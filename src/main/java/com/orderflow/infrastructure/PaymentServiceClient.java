package com.orderflow.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class PaymentServiceClient {

    private static final Logger log = LoggerFactory.getLogger(PaymentServiceClient.class);

    public void charge(UUID customerId, BigDecimal amount) {
        log.info("Charging customer {} amount {}", customerId, amount);
        // In production: HTTP call to payment gateway (Stripe, etc.)
        simulateLatency();
    }

    public void refund(UUID orderId) {
        log.info("Refunding order {}", orderId);
        simulateLatency();
    }

    private void simulateLatency() {
        try { Thread.sleep(50); } catch (InterruptedException ignored) {}
    }
}
