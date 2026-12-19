package edu.ddd.cp.hexagonal.orders.application.service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import edu.ddd.cp.hexagonal.orders.application.command.AddCustomerOrderLineCommand;
import edu.ddd.cp.hexagonal.orders.application.command.ChangeCustomerOrderLineQuantityCommand;
import edu.ddd.cp.hexagonal.orders.application.command.RemoveCustomerOrderLineCommand;
import edu.ddd.cp.hexagonal.orders.application.port.in.ManageCustomerOrderUseCase;
import edu.ddd.cp.hexagonal.orders.application.port.out.CompletedOrdersPublisher;
import edu.ddd.cp.hexagonal.orders.application.port.out.CustomerOrderCompletedEvent;
import edu.ddd.cp.hexagonal.orders.application.port.out.CustomerOrderRepository;
import edu.ddd.cp.hexagonal.orders.application.port.out.MenuItemRepository;
import edu.ddd.cp.hexagonal.orders.application.port.out.OrderCalendarPort;
import edu.ddd.cp.hexagonal.orders.domain.CustomerOrder;
import edu.ddd.cp.hexagonal.orders.domain.MenuItem;
import edu.ddd.cp.hexagonal.orders.domain.MenuItemSnapshot;
import edu.ddd.cp.shared.kernel.BusinessRuleException;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Order lifecycle use cases. Completion publishes CustomerOrderCompleted through the
 * output port in the same transaction as the COMPLETED state transition.
 */
@Service("hexagonalOrderService")
public class OrderService implements ManageCustomerOrderUseCase {

	private final CustomerOrderRepository orderRepository;

	private final MenuItemRepository menuItemRepository;

	private final CompletedOrdersPublisher completedOrdersPublisher;

	private final OrderCalendarPort calendar;

	private final String currency;

	public OrderService(CustomerOrderRepository orderRepository, MenuItemRepository menuItemRepository,
			CompletedOrdersPublisher completedOrdersPublisher, OrderCalendarPort calendar,
			@Value("${app.restaurant.currency:RUB}") String currency) {
		this.orderRepository = orderRepository;
		this.menuItemRepository = menuItemRepository;
		this.completedOrdersPublisher = completedOrdersPublisher;
		this.calendar = calendar;
		this.currency = currency;
	}

	@Override
	@Transactional
	public UUID createDraft() {
		CustomerOrder order = CustomerOrder.draft(UUID.randomUUID(), calendar.now());
		orderRepository.save(order);
		return order.id();
	}

	@Override
	@Transactional
	public void addLine(AddCustomerOrderLineCommand command) {
		if (command.menuItemId() == null) {
			throw new BusinessRuleException("Не выбрано блюдо меню");
		}
		CustomerOrder order = lockOrder(command.orderId());
		MenuItem menuItem = menuItemRepository.findById(command.menuItemId())
			.orElseThrow(() -> new BusinessRuleException("Позиция меню не найдена"));
		order.addLine(UUID.randomUUID(), menuItem.id(), menuItem.name(), menuItem.price(), command.quantity());
		orderRepository.save(order);
	}

	@Override
	@Transactional
	public void changeLineQuantity(ChangeCustomerOrderLineQuantityCommand command) {
		if (command.lineId() == null) {
			throw new BusinessRuleException("Не выбрана позиция заказа");
		}
		CustomerOrder order = lockOrder(command.orderId());
		order.changeLineQuantity(command.lineId(), command.quantity());
		orderRepository.save(order);
	}

	@Override
	@Transactional
	public void removeLine(RemoveCustomerOrderLineCommand command) {
		if (command.lineId() == null) {
			throw new BusinessRuleException("Не выбрана позиция заказа");
		}
		CustomerOrder order = lockOrder(command.orderId());
		order.removeLine(command.lineId());
		orderRepository.save(order);
	}

	@Override
	@Transactional
	public void place(UUID orderId) {
		CustomerOrder order = lockOrder(orderId);
		Map<UUID, MenuItemSnapshot> menu = menuItemRepository.findAll()
			.stream()
			.collect(Collectors.toMap(MenuItem::id, MenuItem::snapshot, (first, second) -> first));
		order.place(menu, calendar.now());
		orderRepository.save(order);
	}

	@Override
	@Transactional
	public void startPreparation(UUID orderId) {
		CustomerOrder order = lockOrder(orderId);
		order.startPreparation(calendar.now());
		orderRepository.save(order);
	}

	@Override
	@Transactional
	public void markLineReady(UUID orderId, UUID lineId) {
		if (lineId == null) {
			throw new BusinessRuleException("Не выбрана позиция заказа");
		}
		CustomerOrder order = lockOrder(orderId);
		order.markLineReady(lineId, calendar.now());
		orderRepository.save(order);
	}

	@Override
	@Transactional
	public void complete(UUID orderId) {
		CustomerOrder order = lockOrder(orderId);
		Instant now = calendar.now();
		boolean newlyCompleted = order.complete(now);
		if (newlyCompleted) {
			completedOrdersPublisher.publish(new CustomerOrderCompletedEvent(order.id(), order.completedAt(),
					order.totalAmount(), currency));
		}
		orderRepository.save(order);
	}

	@Override
	@Transactional
	public void cancel(UUID orderId) {
		CustomerOrder order = lockOrder(orderId);
		order.cancel(calendar.now());
		orderRepository.save(order);
	}

	private CustomerOrder lockOrder(UUID orderId) {
		if (orderId == null) {
			throw new BusinessRuleException("Не выбран заказ");
		}
		return orderRepository.lockById(orderId)
			.orElseThrow(() -> new BusinessRuleException("Заказ не найден"));
	}

}
