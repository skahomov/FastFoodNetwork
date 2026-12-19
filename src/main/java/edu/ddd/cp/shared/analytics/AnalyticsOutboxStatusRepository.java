package edu.ddd.cp.shared.analytics;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AnalyticsOutboxStatusRepository {

	private final JdbcClient jdbcClient;

	public AnalyticsOutboxStatusRepository(JdbcClient jdbcClient) {
		this.jdbcClient = jdbcClient;
	}

	public OutboxStatus currentStatus() {
		long pending = jdbcClient.sql("SELECT count(*) FROM analytics_outbox WHERE processed_at IS NULL")
			.query(Long.class)
			.single();
		String lastError = jdbcClient.sql("""
				SELECT last_error
				FROM analytics_outbox
				WHERE last_error IS NOT NULL
				ORDER BY created_at DESC
				LIMIT 1
				""")
			.query(String.class)
			.optional()
			.orElse(null);
		return new OutboxStatus(pending, lastError);
	}

}
