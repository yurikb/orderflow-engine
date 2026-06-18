package com.orderflow.domain;

public enum OrderStatus {
    PENDING,
    PAID,
    INVENTORY_RESERVED,
    COMPLETED,
    CANCELLED,
    FAILED;

    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case PENDING -> next == PAID || next == CANCELLED || next == FAILED;
            case PAID -> next == INVENTORY_RESERVED || next == CANCELLED || next == FAILED;
            case INVENTORY_RESERVED -> next == COMPLETED || next == CANCELLED || next == FAILED;
            case COMPLETED, CANCELLED, FAILED -> false;
        };
    }
}
