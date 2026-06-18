package com.orderflow.api;

import com.orderflow.domain.Order;
import com.orderflow.domain.OrderItem;
import com.orderflow.service.OrderSagaOrchestrator;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderSagaOrchestrator sagaOrchestrator;

    public OrderController(OrderSagaOrchestrator sagaOrchestrator) {
        this.sagaOrchestrator = sagaOrchestrator;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@RequestBody CreateOrderRequest request) {
        List<OrderItem> items = request.items().stream()
            .map(i -> new OrderItem(i.productId(), i.productName(), i.quantity(), i.price()))
            .toList();

        Order order = sagaOrchestrator.createOrder(request.customerId(), items);
        return ResponseEntity.ok(new OrderResponse(order.getId(), order.getStatus().name(), order.getTotalAmount().toString()));
    }

    @PostMapping("/{orderId}/pay")
    public ResponseEntity<OrderResponse> pay(@PathVariable UUID orderId) {
        sagaOrchestrator.processPayment(orderId);
        return ResponseEntity.ok(new OrderResponse(orderId, "PAID", null));
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<Void> cancel(@PathVariable UUID orderId, @RequestParam(defaultValue = "Customer request") String reason) {
        sagaOrchestrator.cancelOrder(orderId, reason);
        return ResponseEntity.noContent().build();
    }

    public record CreateOrderRequest(UUID customerId, List<ItemRequest> items) {}
    public record ItemRequest(UUID productId, String productName, Integer quantity, java.math.BigDecimal price) {}
    public record OrderResponse(UUID orderId, String status, String total) {}
}
