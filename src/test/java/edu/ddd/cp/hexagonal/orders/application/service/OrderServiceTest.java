package edu.ddd.cp.hexagonal.orders.application.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.orders.application.command.AddCustomerOrderLineCommand;
import edu.ddd.cp.hexagonal.orders.application.port.out.CompletedOrdersPublisher;
import edu.ddd.cp.hexagonal.orders.application.port.out.CustomerOrderCompletedEvent;
import edu.ddd.cp.hexagonal.orders.application.port.out.CustomerOrderRepository;
import edu.ddd.cp.hexagonal.orders.application.port.out.MenuItemRepository;
import edu.ddd.cp.hexagonal.orders.domain.CustomerOrder;
import edu.ddd.cp.hexagonal.orders.domain.CustomerOrderStatus;
import edu.ddd.cp.hexagonal.orders.domain.MenuItem;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Use-case test with in-memory output adapters: proves that the application layer
 * depends only on ports and can be exercised without Spring or a database.
 */
class OrderServiceTest {

	private static final UUID BURGER_ID = UUID.fromString("33333333-3333-3333-3333-333333333301");

	private static final UUID FRIES_ID = UUID.fromString("33333333-3333-3333-3333-333333333302");

	@Test
	void completesOrderAndPublishesSingleEventUsingOnlyFakePorts() {
		InMemoryOrderRepository orders = new InMemoryOrderRepository();
		InMemoryMenuRepository menu = new InMemoryMenuRepository(
				new MenuItem(BURGER_ID, "Чизбургер", new BigDecimal("349.00")),
				new MenuItem(FRIES_ID, "Картофель фри", new BigDecimal("149.00")));
		RecordingPublisher publisher = new RecordingPublisher();
		Instant now = Instant.parse("2026-12-19T10:00:00Z");
		OrderService service = new OrderService(orders, menu, publisher, () -> now, "RUB");

		UUID orderId = service.createDraft();
		service.addLine(new AddCustomerOrderLineCommand(orderId, BURGER_ID, 2));
		service.addLine(new AddCustomerOrderLineCommand(orderId, FRIES_ID, 1));
		service.place(orderId);
		service.startPreparation(orderId);
		UUID burgerLineId = orders.lockById(orderId).orElseThrow().lines().get(0).id();
		UUID friesLineId = orders.lockById(orderId).orElseThrow().lines().get(1).id();
		service.markLineReady(orderId, burgerLineId);
		service.markLineReady(orderId, friesLineId);

		assertThat(orders.lockById(orderId).orElseThrow().status()).isEqualTo(CustomerOrderStatus.READY);

		service.complete(orderId);
		service.complete(orderId);

		CustomerOrder order = orders.lockById(orderId).orElseThrow();
		assertThat(order.status()).isEqualTo(CustomerOrderStatus.COMPLETED);
		assertThat(order.completedAt()).isEqualTo(now);
		assertThat(order.totalAmount()).isEqualByComparingTo("847.00");
		assertThat(publisher.events).hasSize(1);
		CustomerOrderCompletedEvent event = publisher.events.get(0);
		assertThat(event.orderId()).isEqualTo(orderId);
		assertThat(event.completedAt()).isEqualTo(now);
		assertThat(event.amount()).isEqualByComparingTo("847.00");
		assertThat(event.currency()).isEqualTo("RUB");
	}

	private static final class InMemoryOrderRepository implements CustomerOrderRepository {

		private final Map<UUID, CustomerOrder> orders = new LinkedHashMap<>();

		@Override
		public Optional<CustomerOrder> lockById(UUID id) {
			return Optional.ofNullable(orders.get(id));
		}

		@Override
		public List<CustomerOrder> findAllNewestFirst() {
			return List.copyOf(orders.values());
		}

		@Override
		public CustomerOrder save(CustomerOrder order) {
			orders.put(order.id(), order);
			return order;
		}

	}

	private static final class InMemoryMenuRepository implements MenuItemRepository {

		private final Map<UUID, MenuItem> items = new LinkedHashMap<>();

		private InMemoryMenuRepository(MenuItem... menuItems) {
			for (MenuItem item : menuItems) {
				items.put(item.id(), item);
			}
		}

		@Override
		public Optional<MenuItem> findById(UUID id) {
			return Optional.ofNullable(items.get(id));
		}

		@Override
		public List<MenuItem> findAll() {
			return List.copyOf(items.values());
		}

	}

	private static final class RecordingPublisher implements CompletedOrdersPublisher {

		private final List<CustomerOrderCompletedEvent> events = new ArrayList<>();

		@Override
		public void publish(CustomerOrderCompletedEvent event) {
			events.add(event);
		}

	}

}
