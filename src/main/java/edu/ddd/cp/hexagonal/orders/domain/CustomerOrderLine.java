package edu.ddd.cp.hexagonal.orders.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;

/**
 * Line of a customer order with snapshots of the menu name and price. Draft changes
 * are allowed until the order is sent to the kitchen; the snapshots are re-fixed at
 * that moment and never change afterwards.
 */
public final class CustomerOrderLine {

	private final UUID id;

	private final UUID menuItemId;

	private String nameSnapshot;

	private BigDecimal priceSnapshot;

	private int quantity;

	private BigDecimal lineTotal;

	private boolean ready;

	private CustomerOrderLine(UUID id, UUID menuItemId, String nameSnapshot, BigDecimal priceSnapshot, int quantity,
			BigDecimal lineTotal, boolean ready) {
		this.id = id;
		this.menuItemId = menuItemId;
		this.nameSnapshot = nameSnapshot;
		this.priceSnapshot = priceSnapshot;
		this.quantity = quantity;
		this.lineTotal = lineTotal;
		this.ready = ready;
	}

	public static CustomerOrderLine create(UUID id, UUID menuItemId, String name, BigDecimal price, int quantity) {
		if (id == null || menuItemId == null) {
			throw new BusinessRuleException("Позиция заказа должна быть привязана к блюду меню");
		}
		BigDecimal normalizedPrice = normalizePrice(price);
		int normalizedQuantity = requireQuantity(quantity);
		return new CustomerOrderLine(id, menuItemId, requireName(name), normalizedPrice, normalizedQuantity,
				lineTotal(normalizedPrice, normalizedQuantity), false);
	}

	public static CustomerOrderLine restore(UUID id, UUID menuItemId, String nameSnapshot, BigDecimal priceSnapshot,
			int quantity, BigDecimal lineTotal, boolean ready) {
		return new CustomerOrderLine(id, menuItemId, nameSnapshot, priceSnapshot, quantity, lineTotal, ready);
	}

	public void changeQuantity(int newQuantity) {
		this.quantity = requireQuantity(newQuantity);
		this.lineTotal = lineTotal(this.priceSnapshot, this.quantity);
	}

	public void refix(String name, BigDecimal price) {
		this.nameSnapshot = requireName(name);
		this.priceSnapshot = normalizePrice(price);
		this.lineTotal = lineTotal(this.priceSnapshot, this.quantity);
	}

	public void markReady() {
		this.ready = true;
	}

	private static String requireName(String name) {
		if (name == null || name.isBlank()) {
			throw new BusinessRuleException("Название позиции заказа не может быть пустым");
		}
		return name.trim();
	}

	private static int requireQuantity(int quantity) {
		if (quantity <= 0) {
			throw new BusinessRuleException("Количество позиции заказа должно быть положительным");
		}
		return quantity;
	}

	private static BigDecimal normalizePrice(BigDecimal price) {
		if (price == null) {
			throw new BusinessRuleException("Цена позиции заказа не указана");
		}
		if (price.signum() < 0) {
			throw new BusinessRuleException("Цена позиции заказа не может быть отрицательной");
		}
		if (price.stripTrailingZeros().scale() > 2) {
			throw new BusinessRuleException("Цена позиции заказа должна иметь не более двух знаков после запятой");
		}
		return price.setScale(2, RoundingMode.UNNECESSARY);
	}

	private static BigDecimal lineTotal(BigDecimal price, int quantity) {
		return price.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.UNNECESSARY);
	}

	public UUID id() {
		return id;
	}

	public UUID menuItemId() {
		return menuItemId;
	}

	public String nameSnapshot() {
		return nameSnapshot;
	}

	public BigDecimal priceSnapshot() {
		return priceSnapshot;
	}

	public int quantity() {
		return quantity;
	}

	public BigDecimal lineTotal() {
		return lineTotal;
	}

	public boolean ready() {
		return ready;
	}

}
