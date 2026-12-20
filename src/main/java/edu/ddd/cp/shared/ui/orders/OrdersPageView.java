package edu.ddd.cp.shared.ui.orders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Shared view model of the Orders and kitchen board pages. Both architecture slices
 * map their own application read models into this shape. Templates use
 * ${orders.orders}, ${orders.menuItems}, ${menuItems}, ${orderRows} and ${kitchen}.
 */
public record OrdersPageView(List<MenuItemRow> menuItems, List<OrderRow> orders) {

	public record MenuItemRow(UUID id, String name, BigDecimal price) {
	}

	public record OrderRow(UUID id, int number, String status, BigDecimal totalAmount, Instant createdAt,
			Instant placedAt, Instant startedAt, Instant readyAt, Instant completedAt, List<LineRow> lines) {
	}

	public record LineRow(UUID id, UUID menuItemId, String nameSnapshot, BigDecimal priceSnapshot, int quantity,
			BigDecimal lineTotal, boolean ready) {
	}

}
