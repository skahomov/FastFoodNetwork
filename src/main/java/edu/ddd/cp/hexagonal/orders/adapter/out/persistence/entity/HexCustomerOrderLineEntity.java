package edu.ddd.cp.hexagonal.orders.adapter.out.persistence.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity(name = "HexCustomerOrderLine")
@Table(name = "customer_order_lines")
public class HexCustomerOrderLineEntity {

	@Id
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private HexCustomerOrderEntity order;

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

	protected HexCustomerOrderLineEntity() {
	}

	public HexCustomerOrderLineEntity(UUID id, UUID menuItemId, String nameSnapshot, BigDecimal priceSnapshot,
			int quantity, BigDecimal lineTotal, boolean ready) {
		this.id = id;
		this.menuItemId = menuItemId;
		this.nameSnapshot = nameSnapshot;
		this.priceSnapshot = priceSnapshot;
		this.quantity = quantity;
		this.lineTotal = lineTotal;
		this.ready = ready;
	}

	void attachTo(HexCustomerOrderEntity order) {
		this.order = order;
	}

	void updateFrom(HexCustomerOrderLineEntity target) {
		this.menuItemId = target.menuItemId;
		this.nameSnapshot = target.nameSnapshot;
		this.priceSnapshot = target.priceSnapshot;
		this.quantity = target.quantity;
		this.lineTotal = target.lineTotal;
		this.ready = target.ready;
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
