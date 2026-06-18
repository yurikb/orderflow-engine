package com.orderflow.infrastructure;

import com.orderflow.domain.OrderEvent;

public interface EventPublisher {
    void publish(OrderEvent event);
}
