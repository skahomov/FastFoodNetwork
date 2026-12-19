package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity(name = "HexStockBatch")
@Table(name = "stock_batches")
public class HexStockBatchEntity {

	@Id
	private UUID id;

	@Column(name = "product_id", nullable = false)
	private UUID productId;

	@Column(name = "purchase_order_line_id")
	private UUID purchaseOrderLineId;

	@Column(name = "quantity_received", nullable = false)
	private BigDecimal quantityReceived;

	@Column(name = "quantity_remaining", nullable = false)
	private BigDecimal quantityRemaining;

	@Column(name = "expiry_date", nullable = false)
	private LocalDate expiryDate;

	@Column(name = "received_at", nullable = false)
	private Instant receivedAt;

	protected HexStockBatchEntity() {
	}

	public HexStockBatchEntity(UUID id, UUID productId, UUID purchaseOrderLineId, BigDecimal quantityReceived,
			BigDecimal quantityRemaining, LocalDate expiryDate, Instant receivedAt) {
		this.id = id;
		this.productId = productId;
		this.purchaseOrderLineId = purchaseOrderLineId;
		this.quantityReceived = quantityReceived;
		this.quantityRemaining = quantityRemaining;
		this.expiryDate = expiryDate;
		this.receivedAt = receivedAt;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProductId() {
		return productId;
	}

	public UUID getPurchaseOrderLineId() {
		return purchaseOrderLineId;
	}

	public BigDecimal getQuantityReceived() {
		return quantityReceived;
	}

	public BigDecimal getQuantityRemaining() {
		return quantityRemaining;
	}

	public LocalDate getExpiryDate() {
		return expiryDate;
	}

	public Instant getReceivedAt() {
		return receivedAt;
	}

}
