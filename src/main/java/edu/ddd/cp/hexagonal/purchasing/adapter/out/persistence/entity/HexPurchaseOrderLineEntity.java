package edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrderLineStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity(name = "HexPurchaseOrderLine")
@Table(name = "purchase_order_lines")
public class HexPurchaseOrderLineEntity {

	@Id
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "purchase_order_id", nullable = false)
	private HexPurchaseOrderEntity purchaseOrder;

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

	protected HexPurchaseOrderLineEntity() {
	}

	public HexPurchaseOrderLineEntity(UUID id, UUID productId, BigDecimal quantity, PurchaseOrderLineStatus status,
			String rejectionReason, Instant inspectedAt) {
		this.id = id;
		this.productId = productId;
		this.quantity = quantity;
		this.status = status;
		this.rejectionReason = rejectionReason;
		this.inspectedAt = inspectedAt;
	}

	void attachTo(HexPurchaseOrderEntity order) {
		this.purchaseOrder = order;
	}

	void updateFrom(HexPurchaseOrderLineEntity target) {
		this.productId = target.productId;
		this.quantity = target.quantity;
		this.status = target.status;
		this.rejectionReason = target.rejectionReason;
		this.inspectedAt = target.inspectedAt;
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
