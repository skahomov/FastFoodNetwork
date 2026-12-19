package edu.ddd.cp.hexagonal.orders.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Menu item reference entry as known by the Orders domain.
 */
public record MenuItem(UUID id, String name, BigDecimal price) {

	public MenuItemSnapshot snapshot() {
		return new MenuItemSnapshot(id, name, price);
	}

}
