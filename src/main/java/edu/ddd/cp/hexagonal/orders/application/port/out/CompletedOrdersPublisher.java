package edu.ddd.cp.hexagonal.orders.application.port.out;

/**
 * Outbound port that publishes CustomerOrderCompleted into the shared transactional
 * outbox from the same transaction that completes the order.
 */
public interface CompletedOrdersPublisher {

	void publish(CustomerOrderCompletedEvent event);

}
