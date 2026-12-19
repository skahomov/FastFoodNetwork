package edu.ddd.cp.hexagonal.purchasing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;

/**
 * Line of a purchase order. The product and quantity are fixed when the order is
 * sent; inspection changes only the line status, rejection reason and inspected_at.
 */
public final class PurchaseOrderLine {

	private final UUID id;

	private final UUID productId;

	private final BigDecimal quantity;

	private PurchaseOrderLineStatus status;

	private String rejectionReason;

	private Instant inspectedAt;

	private PurchaseOrderLine(UUID id, UUID productId, BigDecimal quantity, PurchaseOrderLineStatus status,
			String rejectionReason, Instant inspectedAt) {
		this.id = id;
		this.productId = productId;
		this.quantity = quantity;
		this.status = status;
		this.rejectionReason = rejectionReason;
		this.inspectedAt = inspectedAt;
	}

	public static PurchaseOrderLine create(UUID id, UUID productId, BigDecimal quantity) {
		if (id == null || productId == null) {
			throw new BusinessRuleException("Строка заказа должна быть привязана к продукту");
		}
		return new PurchaseOrderLine(id, productId,
				Quantity.requirePositive(quantity, "Количество в строке заказа должно быть положительным"),
				PurchaseOrderLineStatus.NEW, null, null);
	}

	public static PurchaseOrderLine restore(UUID id, UUID productId, BigDecimal quantity,
			PurchaseOrderLineStatus status, String rejectionReason, Instant inspectedAt) {
		return new PurchaseOrderLine(id, productId, quantity, status, rejectionReason, inspectedAt);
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

	public UUID id() {
		return id;
	}

	public UUID productId() {
		return productId;
	}

	public BigDecimal quantity() {
		return quantity;
	}

	public PurchaseOrderLineStatus status() {
		return status;
	}

	public String rejectionReason() {
		return rejectionReason;
	}

	public Instant inspectedAt() {
		return inspectedAt;
	}

}
