package com.orderflow.infrastructure;

import com.orderflow.domain.Order;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Component
public class OrderReadModelUpdater {

    private static final Logger log = LoggerFactory.getLogger(OrderReadModelUpdater.class);
    private static final String CACHE_PREFIX = "order:read:";
    private static final Duration TTL = Duration.ofMinutes(30);

    private final RedisTemplate<String, Object> redisTemplate;

    public OrderReadModelUpdater(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void updateReadModel(Order order) {
        String key = CACHE_PREFIX + order.getId();
        try {
            redisTemplate.opsForValue().set(key, order, TTL);
            log.debug("Read model updated for order {}", order.getId());
        } catch (Exception e) {
            log.warn("Failed to update read model for order {}: {}", order.getId(), e.getMessage());
        }
    }

    public void evictReadModel(String orderId) {
        redisTemplate.delete(CACHE_PREFIX + orderId);
    }
}
