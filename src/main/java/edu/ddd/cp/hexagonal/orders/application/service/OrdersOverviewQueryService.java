package edu.ddd.cp.hexagonal.orders.application.service;

import java.util.List;

import edu.ddd.cp.hexagonal.orders.application.port.in.QueryOrdersUseCase;
import edu.ddd.cp.hexagonal.orders.application.port.out.CustomerOrderRepository;
import edu.ddd.cp.hexagonal.orders.application.port.out.MenuItemRepository;
import edu.ddd.cp.hexagonal.orders.application.query.OrdersOverview;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service("hexagonalOrdersOverviewQueryService")
public class OrdersOverviewQueryService implements QueryOrdersUseCase {

	private final CustomerOrderRepository orderRepository;

	private final MenuItemRepository menuItemRepository;

	public OrdersOverviewQueryService(CustomerOrderRepository orderRepository,
			MenuItemRepository menuItemRepository) {
		this.orderRepository = orderRepository;
		this.menuItemRepository = menuItemRepository;
	}

	@Override
	@Transactional(readOnly = true)
	public OrdersOverview getOverview() {
		List<OrdersOverview.MenuItemRow> menuItems = menuItemRepository.findAll()
			.stream()
			.sorted((left, right) -> left.name().compareToIgnoreCase(right.name()))
			.map(item -> new OrdersOverview.MenuItemRow(item.id(), item.name(), item.price()))
			.toList();
		List<OrdersOverview.OrderRow> orders = orderRepository.findAllNewestFirst()
			.stream()
			.map(order -> new OrdersOverview.OrderRow(order.id(), order.status().name(), order.totalAmount(),
					order.createdAt(), order.placedAt(), order.startedAt(), order.readyAt(), order.completedAt(),
					order.lines()
						.stream()
						.map(line -> new OrdersOverview.LineRow(line.id(), line.menuItemId(), line.nameSnapshot(),
								line.priceSnapshot(), line.quantity(), line.lineTotal(), line.ready()))
						.toList()))
			.toList();
		return new OrdersOverview(menuItems, orders);
	}

}
