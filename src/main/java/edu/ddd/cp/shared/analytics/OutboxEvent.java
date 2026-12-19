package edu.ddd.cp.shared.analytics;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Pending outbox event read by the relay. The payload is stored as JSON in PostgreSQL
 * and projected into typed columns for delivery to ClickHouse.
 */
public record OutboxEvent(UUID id, String eventType, UUID aggregateId, UUID orderId, Instant completedAt,
		BigDecimal amount, String currency, String sourceArchitecture, int attempts) {
}
