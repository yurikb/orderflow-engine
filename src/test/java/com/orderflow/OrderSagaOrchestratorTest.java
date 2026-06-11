package com.orderflow;

import com.orderflow.domain.*;
import com.orderflow.infrastructure.*;
import com.orderflow.service.OrderSagaOrchestrator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
@Testcontainers
class OrderSagaOrchestratorTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("orderflow_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private OrderSagaOrchestrator orchestrator;

    @Autowired
    private OrderRepository orderRepository;

    @MockBean
    private PaymentServiceClient paymentClient;

    @MockBean
    private InventoryServiceClient inventoryClient;

    @MockBean
    private EventPublisher eventPublisher;

    private UUID customerId;

    @BeforeEach
    void setUp() {
        customerId = UUID.randomUUID();
    }

    @Test
    void shouldCreateOrder() {
        List<OrderItem> items = List.of(
            new OrderItem(UUID.randomUUID(), "Widget", 2, new BigDecimal("29.99"))
        );

        Order order = orchestrator.createOrder(customerId, items);

        assertThat(order).isNotNull();
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getTotalAmount()).isEqualByComparingTo(new BigDecimal("59.98"));
        verify(eventPublisher).publish(any(OrderEvent.class));
    }

    @Test
    void shouldProcessFullSaga() {
        List<OrderItem> items = List.of(
            new OrderItem(UUID.randomUUID(), "Gadget", 1, new BigDecimal("99.99"))
        );
        Order order = orchestrator.createOrder(customerId, items);

        orchestrator.processPayment(order.getId());

        Order completed = orderRepository.findById(order.getId()).orElseThrow();
        assertThat(completed.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(paymentClient).charge(any(), any());
        verify(inventoryClient).reserve(any(), anyInt());
    }

    @Test
    void shouldCancelOrderWithCompensation() {
        List<OrderItem> items = List.of(
            new OrderItem(UUID.randomUUID(), "Thing", 1, new BigDecimal("10.00"))
        );
        Order order = orchestrator.createOrder(customerId, items);
        orchestrator.processPayment(order.getId());

        orchestrator.cancelOrder(order.getId(), "Customer changed mind");

        Order cancelled = orderRepository.findById(order.getId()).orElseThrow();
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(paymentClient).refund(order.getId());
        verify(inventoryClient).release(any(), anyInt());
    }

    @Test
    void shouldRejectInvalidStatusTransition() {
        List<OrderItem> items = List.of(
            new OrderItem(UUID.randomUUID(), "Widget", 1, new BigDecimal("10.00"))
        );
        Order order = orchestrator.createOrder(customerId, items);

        assertThatThrownBy(() -> orchestrator.completeOrder(order.getId()))
            .isInstanceOf(OrderDomainException.class)
            .hasMessageContaining("Invalid transition");
    }

    @Test
    void shouldHandlePaymentFailure() {
        doThrow(new RuntimeException("Payment gateway timeout"))
            .when(paymentClient).charge(any(), any());

        List<OrderItem> items = List.of(
            new OrderItem(UUID.randomUUID(), "Widget", 1, new BigDecimal("10.00"))
        );
        Order order = orchestrator.createOrder(customerId, items);

        orchestrator.processPayment(order.getId());

        Order failed = orderRepository.findById(order.getId()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(OrderStatus.FAILED);
    }
}
