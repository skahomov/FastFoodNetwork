package edu.ddd.cp.shared.analytics;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Transactional outbox writer. Called from the same transaction that completes a
 * customer order, so the order state change and the analytics event commit together.
 */
@Component
public class AnalyticsOutboxWriter {

	private final JdbcClient jdbcClient;

	public AnalyticsOutboxWriter(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	public UUID enqueueCompletedOrder(UUID orderId, Instant completedAt, BigDecimal amount, String currency,
			String sourceArchitecture) {
		UUID eventId = UUID.randomUUID();
		String payload = "{\"orderId\":\"" + orderId + "\",\"completedAt\":\"" + completedAt + "\",\"amount\":"
				+ amount.toPlainString() + ",\"currency\":\"" + escape(currency) + "\",\"sourceArchitecture\":\""
				+ escape(sourceArchitecture) + "\"}";
		OffsetDateTime occurredAt = OffsetDateTime.ofInstant(completedAt, ZoneOffset.UTC);
		jdbcClient.sql("""
				INSERT INTO analytics_outbox
				    (id, event_type, aggregate_id, payload_json, created_at, attempts, next_attempt_at)
				VALUES (:id, 'CustomerOrderCompleted', :aggregateId, CAST(:payload AS jsonb), :createdAt, 0, :createdAt)
				ON CONFLICT (event_type, aggregate_id) DO NOTHING
				""")
			.param("id", eventId)
			.param("aggregateId", orderId)
			.param("payload", payload)
			.param("createdAt", occurredAt)
			.update();
		return eventId;
	}

	private static String escape(String value) {
		return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
	}

}
