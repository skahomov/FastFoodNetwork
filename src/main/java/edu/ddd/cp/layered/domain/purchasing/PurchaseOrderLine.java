package edu.ddd.cp.layered.domain.purchasing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Line of a purchase order. The product and quantity are fixed when the order is
 * sent; inspection changes only the line status, rejection reason and inspected_at.
 */
@Entity(name = "LayeredPurchaseOrderLine")
@Table(name = "purchase_order_lines")
public class PurchaseOrderLine {

	@Id
	private UUID id;

	@Column(name = "product_id", nullable = false)
	private UUID productId;

	@Column(nullable = false)
	private BigDecimal quantity;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PurchaseOrderLineStatus status;

	@Column(name = "rejection_reason")
	private String rejectionReason;

	@Column(name = "inspected_at")
	private Instant inspectedAt;

	protected PurchaseOrderLine() {
	}

	private PurchaseOrderLine(UUID id, UUID productId, BigDecimal quantity) {
		if (id == null || productId == null) {
			throw new BusinessRuleException("Строка заказа должна быть привязана к продукту");
		}
		this.id = id;
		this.productId = productId;
		this.quantity = Quantity.requirePositive(quantity, "Количество в строке заказа должно быть положительным");
		this.status = PurchaseOrderLineStatus.NEW;
	}

	public static PurchaseOrderLine create(UUID id, UUID productId, BigDecimal quantity) {
		return new PurchaseOrderLine(id, productId, quantity);
	}

	public boolean isNew() {
		return status == PurchaseOrderLineStatus.NEW;
	}

	public void accept(Instant now) {
		ensureNew();
		this.status = PurchaseOrderLineStatus.ACCEPTED;
		this.inspectedAt = now;
	}

	public void reject(String reason, Instant now) {
		ensureNew();
		this.status = PurchaseOrderLineStatus.REJECTED;
		String normalized = reason == null ? null : reason.trim();
		this.rejectionReason = normalized == null || normalized.isEmpty() ? null : normalized;
		this.inspectedAt = now;
	}

	private void ensureNew() {
		if (status != PurchaseOrderLineStatus.NEW) {
			throw new BusinessRuleException("Решение по строке поставки уже принято");
		}
	}

	public UUID getId() {
		return id;
	}

	public UUID getProductId() {
		return productId;
	}

	public BigDecimal getQuantity() {
		return quantity;
	}

	public PurchaseOrderLineStatus getStatus() {
		return status;
	}

	public String getRejectionReason() {
		return rejectionReason;
	}

	public Instant getInspectedAt() {
		return inspectedAt;
	}

}
