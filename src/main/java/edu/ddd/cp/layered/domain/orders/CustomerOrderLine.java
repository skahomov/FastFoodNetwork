package edu.ddd.cp.layered.domain.orders;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Line of a customer order with snapshots of the menu name and price. Draft changes
 * are allowed until the order is sent to the kitchen; the snapshots are re-fixed at
 * that moment and never change afterwards.
 */
@Entity(name = "LayeredCustomerOrderLine")
@Table(name = "customer_order_lines")
public class CustomerOrderLine {

	@Id
	private UUID id;

	@Column(name = "menu_item_id", nullable = false)
	private UUID menuItemId;

	@Column(name = "name_snapshot", nullable = false)
	private String nameSnapshot;

	@Column(name = "price_snapshot", nullable = false)
	private BigDecimal priceSnapshot;

	@Column(nullable = false)
	private int quantity;

	@Column(name = "line_total", nullable = false)
	private BigDecimal lineTotal;

	@Column(name = "is_ready", nullable = false)
	private boolean ready;

	protected CustomerOrderLine() {
	}

	private CustomerOrderLine(UUID id, UUID menuItemId, String name, BigDecimal price, int quantity) {
		if (id == null || menuItemId == null) {
			throw new BusinessRuleException("Позиция заказа должна быть привязана к блюду меню");
		}
		this.id = id;
		this.menuItemId = menuItemId;
		this.nameSnapshot = requireName(name);
		this.priceSnapshot = normalizePrice(price);
		this.quantity = requireQuantity(quantity);
		this.lineTotal = lineTotal(this.priceSnapshot, this.quantity);
		this.ready = false;
	}

	public static CustomerOrderLine create(UUID id, UUID menuItemId, String name, BigDecimal price, int quantity) {
		return new CustomerOrderLine(id, menuItemId, name, price, quantity);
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

	public UUID getId() {
		return id;
	}

	public UUID getMenuItemId() {
		return menuItemId;
	}

	public String getNameSnapshot() {
		return nameSnapshot;
	}

	public BigDecimal getPriceSnapshot() {
		return priceSnapshot;
	}

	public int getQuantity() {
		return quantity;
	}

	public BigDecimal getLineTotal() {
		return lineTotal;
	}

	public boolean isReady() {
		return ready;
	}

}
