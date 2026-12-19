package edu.ddd.cp.layered.application.orders;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import edu.ddd.cp.config.RestaurantProperties;
import edu.ddd.cp.layered.domain.orders.CustomerOrder;
import edu.ddd.cp.layered.domain.orders.CustomerOrderLine;
import edu.ddd.cp.layered.domain.orders.MenuItem;
import edu.ddd.cp.layered.domain.orders.MenuItemSnapshot;
import edu.ddd.cp.layered.infrastructure.orders.CustomerOrderRepository;
import edu.ddd.cp.layered.infrastructure.orders.MenuItemRepository;
import edu.ddd.cp.shared.analytics.AnalyticsOutboxWriter;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service of the Orders context in the layered implementation. Customer
 * order completion writes the CustomerOrderCompleted outbox event in the same
 * transaction as the COMPLETED transition.
 */
@Service("layeredOrderService")
public class OrderService {

	private final CustomerOrderRepository orderRepository;

	private final MenuItemRepository menuItemRepository;

	private final AnalyticsOutboxWriter outboxWriter;

	private final RestaurantProperties restaurantProperties;

	private final RestaurantCalendar calendar;

	public OrderService(CustomerOrderRepository orderRepository, MenuItemRepository menuItemRepository,
			AnalyticsOutboxWriter outboxWriter, RestaurantProperties restaurantProperties,
			RestaurantCalendar calendar) {
		this.orderRepository = orderRepository;
		this.menuItemRepository = menuItemRepository;
		this.outboxWriter = outboxWriter;
		this.restaurantProperties = restaurantProperties;
		this.calendar = calendar;
	}

	@Transactional
	public UUID createDraft() {
		CustomerOrder order = CustomerOrder.draft(UUID.randomUUID(), calendar.now());
		orderRepository.save(order);
		return order.getId();
	}

	@Transactional
	public void addLine(UUID orderId, UUID menuItemId, int quantity) {
		if (menuItemId == null) {
			throw new BusinessRuleException("Не выбрано блюдо меню");
		}
		CustomerOrder order = lockOrder(orderId);
		MenuItem menuItem = menuItemRepository.findById(menuItemId)
			.orElseThrow(() -> new BusinessRuleException("Позиция меню не найдена"));
		order.addLine(UUID.randomUUID(), menuItem.getId(), menuItem.getName(), menuItem.getPrice(), quantity);
		orderRepository.save(order);
	}

	@Transactional
	public void changeLineQuantity(UUID orderId, UUID lineId, int quantity) {
		if (lineId == null) {
			throw new BusinessRuleException("Не выбрана позиция заказа");
		}
		CustomerOrder order = lockOrder(orderId);
		order.changeLineQuantity(lineId, quantity);
		orderRepository.save(order);
	}

	@Transactional
	public void removeLine(UUID orderId, UUID lineId) {
		if (lineId == null) {
			throw new BusinessRuleException("Не выбрана позиция заказа");
		}
		CustomerOrder order = lockOrder(orderId);
		order.removeLine(lineId);
		orderRepository.save(order);
	}

	@Transactional
	public void place(UUID orderId) {
		CustomerOrder order = lockOrder(orderId);
		Map<UUID, MenuItemSnapshot> menu = menuItemRepository.findAll()
			.stream()
			.collect(Collectors.toMap(MenuItem::getId, MenuItem::snapshot, (first, second) -> first));
		order.place(menu, calendar.now());
		orderRepository.save(order);
	}

	@Transactional
	public void startPreparation(UUID orderId) {
		CustomerOrder order = lockOrder(orderId);
		order.startPreparation(calendar.now());
		orderRepository.save(order);
	}

	@Transactional
	public void markLineReady(UUID orderId, UUID lineId) {
		if (lineId == null) {
			throw new BusinessRuleException("Не выбрана позиция заказа");
		}
		CustomerOrder order = lockOrder(orderId);
		order.markLineReady(lineId, calendar.now());
		orderRepository.save(order);
	}

	@Transactional
	public void complete(UUID orderId) {
		CustomerOrder order = lockOrder(orderId);
		Instant now = calendar.now();
		boolean newlyCompleted = order.complete(now);
		if (newlyCompleted) {
			outboxWriter.enqueueCompletedOrder(order.getId(), order.getCompletedAt(), order.getTotalAmount(),
					restaurantProperties.currency(), "layered");
		}
		orderRepository.save(order);
	}

	@Transactional
	public void cancel(UUID orderId) {
		CustomerOrder order = lockOrder(orderId);
		order.cancel(calendar.now());
		orderRepository.save(order);
	}

	@Transactional(readOnly = true)
	public OrdersOverview getOverview() {
		List<OrdersOverview.MenuItemRow> menuItems = menuItemRepository.findAllByOrderByNameAsc()
			.stream()
			.map(item -> new OrdersOverview.MenuItemRow(item.getId(), item.getName(), item.getPrice()))
			.toList();
		List<OrdersOverview.OrderRow> orders = orderRepository.findAllByOrderByCreatedAtDescIdDesc()
			.stream()
			.map(order -> new OrdersOverview.OrderRow(order.getId(), order.getStatus().name(), order.getTotalAmount(),
					order.getCreatedAt(), order.getPlacedAt(), order.getStartedAt(), order.getReadyAt(),
					order.getCompletedAt(),
					order.getLines()
						.stream()
						.map(line -> new OrdersOverview.LineRow(line.getId(), line.getMenuItemId(),
								line.getNameSnapshot(), line.getPriceSnapshot(), line.getQuantity(),
								line.getLineTotal(), line.isReady()))
						.toList()))
			.toList();
		return new OrdersOverview(menuItems, orders);
	}

	private CustomerOrder lockOrder(UUID orderId) {
		if (orderId == null) {
			throw new BusinessRuleException("Не выбран заказ");
		}
		return orderRepository.lockById(orderId)
			.orElseThrow(() -> new BusinessRuleException("Заказ не найден"));
	}

}
