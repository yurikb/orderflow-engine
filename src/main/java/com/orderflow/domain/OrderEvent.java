package com.orderflow.domain;

import java.time.Instant;
import java.util.UUID;

public record OrderEvent(
    UUID eventId,
    UUID orderId,
    String eventType,
    String payload,
    Instant occurredAt,
    String correlationId
) {
    public OrderEvent {
        if (eventId == null) eventId = UUID.randomUUID();
        if (occurredAt == null) occurredAt = Instant.now();
    }

    public static OrderEvent orderCreated(UUID orderId, String payload, String correlationId) {
        return new OrderEvent(UUID.randomUUID(), orderId, "ORDER_CREATED", payload, Instant.now(), correlationId);
    }

    public static OrderEvent paymentCompleted(UUID orderId, String payload, String correlationId) {
        return new OrderEvent(UUID.randomUUID(), orderId, "PAYMENT_COMPLETED", payload, Instant.now(), correlationId);
    }

    public static OrderEvent inventoryReserved(UUID orderId, String payload, String correlationId) {
        return new OrderEvent(UUID.randomUUID(), orderId, "INVENTORY_RESERVED", payload, Instant.now(), correlationId);
    }

    public static OrderEvent orderCompleted(UUID orderId, String payload, String correlationId) {
        return new OrderEvent(UUID.randomUUID(), orderId, "ORDER_COMPLETED", payload, Instant.now(), correlationId);
    }

    public static OrderEvent orderCancelled(UUID orderId, String payload, String correlationId) {
        return new OrderEvent(UUID.randomUUID(), orderId, "ORDER_CANCELLED", payload, Instant.now(), correlationId);
    }
}
