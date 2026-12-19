package edu.ddd.cp.hexagonal.orders.adapter.out.persistence;

import java.util.List;

import edu.ddd.cp.hexagonal.orders.adapter.out.persistence.entity.HexCustomerOrderEntity;
import edu.ddd.cp.hexagonal.orders.adapter.out.persistence.entity.HexCustomerOrderLineEntity;
import edu.ddd.cp.hexagonal.orders.adapter.out.persistence.entity.HexMenuItemEntity;
import edu.ddd.cp.hexagonal.orders.domain.CustomerOrder;
import edu.ddd.cp.hexagonal.orders.domain.CustomerOrderLine;
import edu.ddd.cp.hexagonal.orders.domain.MenuItem;

/**
 * Explicit mapping between the pure Orders domain and JPA persistence entities.
 */
final class OrdersPersistenceMapper {

	private OrdersPersistenceMapper() {
	}

	static CustomerOrder toDomain(HexCustomerOrderEntity entity) {
		List<CustomerOrderLine> lines = entity.getLines()
			.stream()
			.map(line -> CustomerOrderLine.restore(line.getId(), line.getMenuItemId(), line.getNameSnapshot(),
					line.getPriceSnapshot(), line.getQuantity(), line.getLineTotal(), line.isReady()))
			.toList();
		return CustomerOrder.restore(entity.getId(), entity.getStatus(), entity.getTotalAmount(),
				entity.getCreatedAt(), entity.getPlacedAt(), entity.getStartedAt(), entity.getReadyAt(),
				entity.getCompletedAt(), lines);
	}

	static HexCustomerOrderEntity toEntity(CustomerOrder order) {
		HexCustomerOrderEntity entity = new HexCustomerOrderEntity(order.id(), order.status(), order.totalAmount(),
				order.createdAt(), order.placedAt(), order.startedAt(), order.readyAt(), order.completedAt());
		for (CustomerOrderLine line : order.lines()) {
			entity.addLine(toLineEntity(line));
		}
		return entity;
	}

	static void applyToEntity(HexCustomerOrderEntity entity, CustomerOrder order) {
		entity.updateFrom(order.status(), order.totalAmount(), order.placedAt(), order.startedAt(), order.readyAt(),
				order.completedAt());
		entity.syncLines(order.lines().stream().map(OrdersPersistenceMapper::toLineEntity).toList());
	}

	static HexCustomerOrderLineEntity toLineEntity(CustomerOrderLine line) {
		return new HexCustomerOrderLineEntity(line.id(), line.menuItemId(), line.nameSnapshot(), line.priceSnapshot(),
				line.quantity(), line.lineTotal(), line.ready());
	}

	static MenuItem toDomain(HexMenuItemEntity entity) {
		return new MenuItem(entity.getId(), entity.getName(), entity.getPrice());
	}

}
