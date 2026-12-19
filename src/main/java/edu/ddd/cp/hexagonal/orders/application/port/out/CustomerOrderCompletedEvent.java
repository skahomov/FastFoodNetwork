package edu.ddd.cp.hexagonal.orders.application.port.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CustomerOrderCompletedEvent(UUID orderId, Instant completedAt, BigDecimal amount, String currency) {
}
