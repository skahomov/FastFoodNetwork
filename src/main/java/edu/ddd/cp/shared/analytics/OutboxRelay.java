package edu.ddd.cp.shared.analytics;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.config.AnalyticsProperties;
import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Relays pending outbox events to ClickHouse using FOR UPDATE SKIP LOCKED.
 * Delivery is at-least-once: a crash between the ClickHouse insert and the PostgreSQL
 * acknowledgement causes a replay, which is harmless because ClickHouse FINAL
 * deduplicates facts by order_id.
 */
@Component
public class OutboxRelay {

	private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

	private static final int BATCH_SIZE = 50;

	private static final int MAX_ERROR_LENGTH = 1000;

	private static final String SELECT_PENDING_SQL = """
			SELECT id,
			       event_type,
			       aggregate_id,
			       payload_json->>'orderId' AS order_id,
			       payload_json->>'completedAt' AS completed_at,
			       (payload_json->>'amount')::numeric AS amount,
			       payload_json->>'currency' AS currency,
			       payload_json->>'sourceArchitecture' AS source_architecture,
			       attempts
			FROM analytics_outbox
			WHERE processed_at IS NULL AND next_attempt_at <= :now
			ORDER BY next_attempt_at, created_at, id
			LIMIT :batchSize
			FOR UPDATE SKIP LOCKED
			""";

	private final JdbcClient jdbcClient;

	private final AnalyticsFactSink factSink;

	private final AnalyticsProperties properties;

	private final RestaurantCalendar calendar;

	private final TransactionTemplate transactionTemplate;

	public OutboxRelay(JdbcClient jdbcClient, AnalyticsFactSink factSink, AnalyticsProperties properties,
			RestaurantCalendar calendar, PlatformTransactionManager transactionManager) {
		this.jdbcClient = jdbcClient;
		this.factSink = factSink;
		this.properties = properties;
		this.calendar = calendar;
		this.transactionTemplate = new TransactionTemplate(transactionManager);
	}

	@Scheduled(fixedDelayString = "${app.analytics.relay-interval-ms:1000}")
	public void scheduledRelay() {
		try {
			RelayResult result = relayPending();
			if (result.processed() > 0 || result.failed() > 0) {
				log.info("Outbox relay finished: processed={}, failed={}", result.processed(), result.failed());
			}
		}
		catch (RuntimeException ex) {
			log.warn("Outbox relay failed: {}", ex.getMessage());
		}
	}

	/**
	 * Processes up to {@link #BATCH_SIZE} events. Every event is claimed, delivered and
	 * acknowledged in its own short transaction, so a slow ClickHouse call never keeps
	 * database locks for a whole batch.
	 */
	public RelayResult relayPending() {
		int processed = 0;
		int failed = 0;
		for (int i = 0; i < BATCH_SIZE; i++) {
			RelayResult result = transactionTemplate.execute(status -> relayNextEvent());
			if (result == null || (result.processed() == 0 && result.failed() == 0)) {
				break;
			}
			processed += result.processed();
			failed += result.failed();
		}
		return new RelayResult(processed, failed);
	}

	/**
	 * Makes every pending event immediately eligible and processes the queue right away.
	 * Used by the "Повторить сейчас" button after ClickHouse recovers.
	 */
	public RelayResult retryNow() {
		Instant now = calendar.now();
		jdbcClient.sql("UPDATE analytics_outbox SET next_attempt_at = :now WHERE processed_at IS NULL")
			.param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
			.update();
		return relayPending();
	}

	private RelayResult relayNextEvent() {
		Instant now = calendar.now();
		List<OutboxEvent> events = jdbcClient.sql(SELECT_PENDING_SQL)
			.param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
			.param("batchSize", 1)
			.query((rs, rowNum) -> {
				UUID aggregateId = rs.getObject("aggregate_id", UUID.class);
				String payloadOrderId = rs.getString("order_id");
				UUID orderId = payloadOrderId != null ? UUID.fromString(payloadOrderId) : aggregateId;
				String completedAt = rs.getString("completed_at");
				return new OutboxEvent(rs.getObject("id", UUID.class), rs.getString("event_type"), aggregateId,
						orderId, Instant.parse(completedAt), rs.getBigDecimal("amount"), rs.getString("currency"),
						rs.getString("source_architecture"), rs.getInt("attempts"));
			})
			.list();
		if (events.isEmpty()) {
			return new RelayResult(0, 0);
		}

		OutboxEvent event = events.get(0);
		try {
			factSink.insertCompletedOrderFact(event);
			jdbcClient.sql("UPDATE analytics_outbox SET processed_at = :now, last_error = NULL WHERE id = :id")
				.param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
				.param("id", event.id())
				.update();
			return new RelayResult(1, 0);
		}
		catch (RuntimeException ex) {
			int attempts = event.attempts() + 1;
			long delayMs = Math.min(1000L * (1L << Math.min(event.attempts(), 20)), properties.maxBackoffMs());
			Instant nextAttemptAt = now.plusMillis(delayMs);
			String error = truncate(describe(ex));
			jdbcClient.sql("""
					UPDATE analytics_outbox
					SET attempts = :attempts,
					    last_error = :error,
					    next_attempt_at = :nextAttemptAt
					WHERE id = :id
					""")
				.param("attempts", attempts)
				.param("error", error)
				.param("nextAttemptAt", OffsetDateTime.ofInstant(nextAttemptAt, ZoneOffset.UTC))
				.param("id", event.id())
				.update();
			log.warn("Outbox event {} failed (attempt {}): {}", event.id(), attempts, error);
			return new RelayResult(0, 1);
		}
	}

	private static String describe(RuntimeException ex) {
		String message = ex.getMessage();
		if (ex.getCause() != null && ex.getCause().getMessage() != null) {
			message = (message != null ? message + ": " : "") + ex.getCause().getMessage();
		}
		return message != null ? message : ex.getClass().getSimpleName();
	}

	private static String truncate(String value) {
		return value.length() <= MAX_ERROR_LENGTH ? value : value.substring(0, MAX_ERROR_LENGTH);
	}

}
