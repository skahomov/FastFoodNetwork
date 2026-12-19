package edu.ddd.cp.hexagonal.orders.adapter.out.analytics;

import edu.ddd.cp.hexagonal.orders.application.port.out.CompletedOrdersPublisher;
import edu.ddd.cp.hexagonal.orders.application.port.out.CustomerOrderCompletedEvent;
import edu.ddd.cp.shared.analytics.AnalyticsOutboxWriter;

import org.springframework.stereotype.Component;

/**
 * Outbound adapter of Orders that publishes CustomerOrderCompleted into the shared
 * transactional outbox. It participates in the completing order's transaction.
 */
@Component("hexCompletedOrdersOutboxAdapter")
public class CompletedOrdersOutboxAdapter implements CompletedOrdersPublisher {

	private final AnalyticsOutboxWriter outboxWriter;

	public CompletedOrdersOutboxAdapter(AnalyticsOutboxWriter outboxWriter) {
		this.outboxWriter = outboxWriter;
	}

	@Override
	public void publish(CustomerOrderCompletedEvent event) {
		outboxWriter.enqueueCompletedOrder(event.orderId(), event.completedAt(), event.amount(), event.currency(),
				"hexagonal");
	}

}
