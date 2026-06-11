package com.orderflow.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class NotificationServiceClient {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceClient.class);

    public void sendOrderConfirmation(UUID customerId, UUID orderId) {
        log.info("Sending order confirmation to customer {} for order {}", customerId, orderId);
    }

    public void sendOrderCancellation(UUID customerId, UUID orderId, String reason) {
        log.info("Sending cancellation to customer {} for order {}: {}", customerId, orderId, reason);
    }
}
