package edu.ddd.cp.shared.analytics;

/**
 * Destination of outbox facts. The production implementation writes to ClickHouse;
 * tests may replace it with a failing/recovering fake to verify retry behaviour.
 */
public interface AnalyticsFactSink {

	void insertCompletedOrderFact(OutboxEvent event);

}
