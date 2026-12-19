package edu.ddd.cp.hexagonal.orders.application.query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read model of the Orders and kitchen board screens produced by the query use case.
 */
public record OrdersOverview(List<MenuItemRow> menuItems, List<OrderRow> orders) {

	public record MenuItemRow(UUID id, String name, BigDecimal price) {
	}

	public record OrderRow(UUID id, String status, BigDecimal totalAmount, Instant createdAt, Instant placedAt,
			Instant startedAt, Instant readyAt, Instant completedAt, List<LineRow> lines) {
	}

	public record LineRow(UUID id, UUID menuItemId, String nameSnapshot, BigDecimal priceSnapshot, int quantity,
			BigDecimal lineTotal, boolean ready) {
	}

}
