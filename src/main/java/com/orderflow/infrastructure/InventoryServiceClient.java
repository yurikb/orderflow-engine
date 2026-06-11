package com.orderflow.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class InventoryServiceClient {

    private static final Logger log = LoggerFactory.getLogger(InventoryServiceClient.class);

    public void reserve(UUID productId, int quantity) {
        log.info("Reserving {} units of product {}", quantity, productId);
        simulateLatency();
    }

    public void release(UUID productId, int quantity) {
        log.info("Releasing {} units of product {}", quantity, productId);
        simulateLatency();
    }

    private void simulateLatency() {
        try { Thread.sleep(30); } catch (InterruptedException ignored) {}
    }
}
