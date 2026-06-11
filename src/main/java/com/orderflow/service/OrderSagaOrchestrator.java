package com.orderflow.service;

import com.orderflow.domain.*;
import com.orderflow.infrastructure.*;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class OrderSagaOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(OrderSagaOrchestrator.class);

    private final OrderRepository orderRepository;
    private final PaymentServiceClient paymentClient;
    private final InventoryServiceClient inventoryClient;
    private final NotificationServiceClient notificationClient;
    private final EventPublisher eventPublisher;
    private final OrderReadModelUpdater readModelUpdater;

    public OrderSagaOrchestrator(OrderRepository orderRepository,
                                  PaymentServiceClient paymentClient,
                                  InventoryServiceClient inventoryClient,
                                  NotificationServiceClient notificationClient,
                                  EventPublisher eventPublisher,
                                  OrderReadModelUpdater readModelUpdater) {
        this.orderRepository = orderRepository;
        this.paymentClient = paymentClient;
        this.inventoryClient = inventoryClient;
        this.notificationClient = notificationClient;
        this.eventPublisher = eventPublisher;
        this.readModelUpdater = readModelUpdater;
    }

    @Transactional
    public Order createOrder(UUID customerId, List<OrderItem> items) {
        Order order = new Order(customerId, items);
        orderRepository.save(order);

        String correlationId = order.getId().toString();
        eventPublisher.publish(OrderEvent.orderCreated(order.getId(), toPayload(order), correlationId));
        readModelUpdater.updateReadModel(order);

        log.info("Order {} created, starting saga", order.getId());
        return order;
    }

    @CircuitBreaker(name = "paymentService", fallbackMethod = "paymentFailedFallback")
    @Retry(name = "paymentService")
    @Bulkhead(name = "paymentService")
    public void processPayment(UUID orderId) {
        Order order = orderRepository.findById(orderId)
            .orElseThrow(() -> new OrderDomainException("Order not found: " + orderId));

        paymentClient.charge(order.getCustomerId(), order.getTotalAmount());
        order.processPayment();
        orderRepository.save(order);

        eventPublisher.publish(OrderEvent.paymentCompleted(orderId, toPayload(order), orderId.toString()));
        readModelUpdater.updateReadModel(order);

        log.info("Payment completed for order {}, proceeding to inventory", orderId);
        reserveInventory(orderId);
    }

    @CircuitBreaker(name = "inventoryService", fallbackMethod = "inventoryFailedFallback")
    @Bulkhead(name = "inventoryService")
    public void reserveInventory(UUID orderId) {
        Order order = orderRepository.findById(orderId)
            .orElseThrow(() -> new OrderDomainException("Order not found: " + orderId));

        for (OrderItem item : order.getItems()) {
            inventoryClient.reserve(item.getProductId(), item.getQuantity());
        }
        order.reserveInventory();
        orderRepository.save(order);

        eventPublisher.publish(OrderEvent.inventoryReserved(orderId, toPayload(order), orderId.toString()));
        readModelUpdater.updateReadModel(order);

        log.info("Inventory reserved for order {}, completing", orderId);
        completeOrder(orderId);
    }

    public void completeOrder(UUID orderId) {
        Order order = orderRepository.findById(orderId)
            .orElseThrow(() -> new OrderDomainException("Order not found: " + orderId));

        order.complete();
        orderRepository.save(order);

        eventPublisher.publish(OrderEvent.orderCompleted(orderId, toPayload(order), orderId.toString()));
        readModelUpdater.updateReadModel(order);
        notificationClient.sendOrderConfirmation(order.getCustomerId(), orderId);

        log.info("Order {} completed successfully", orderId);
    }

    public void cancelOrder(UUID orderId, String reason) {
        Order order = orderRepository.findById(orderId)
            .orElseThrow(() -> new OrderDomainException("Order not found: " + orderId));

        try {
            if (order.getStatus().ordinal() >= OrderStatus.PAID.ordinal()) {
                paymentClient.refund(orderId);
            }
            if (order.getStatus().ordinal() >= OrderStatus.INVENTORY_RESERVED.ordinal()) {
                for (OrderItem item : order.getItems()) {
                    inventoryClient.release(item.getProductId(), item.getQuantity());
                }
            }
        } catch (Exception e) {
            log.error("Compensation failed for order {}, manual intervention required", orderId, e);
        }

        order.cancel(reason);
        orderRepository.save(order);

        eventPublisher.publish(OrderEvent.orderCancelled(orderId, reason, orderId.toString()));
        readModelUpdater.updateReadModel(order);

        log.info("Order {} cancelled: {}", orderId, reason);
    }

    // Circuit breaker fallbacks
    private void paymentFailedFallback(UUID orderId, Throwable t) {
        log.error("Payment service unavailable for order {}, queuing for retry", orderId, t);
        orderRepository.findById(orderId).ifPresent(order -> {
            order.fail("Payment service unavailable");
            orderRepository.save(order);
        });
    }

    private void inventoryFailedFallback(UUID orderId, Throwable t) {
        log.error("Inventory service unavailable for order {}, triggering compensation", orderId, t);
        cancelOrder(orderId, "Inventory service unavailable");
    }

    private String toPayload(Order order) {
        return String.format("{\"orderId\":\"%s\",\"status\":\"%s\",\"total\":%s}",
            order.getId(), order.getStatus(), order.getTotalAmount());
    }
}
