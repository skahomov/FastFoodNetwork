package edu.ddd.cp.hexagonal.orders.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Current menu item data used to snapshot a line when it is added or when the order
 * is transferred to the kitchen.
 */
public record MenuItemSnapshot(UUID id, String name, BigDecimal price) {
}
