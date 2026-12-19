package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.domain.MovementKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity(name = "HexStockMovement")
@Table(name = "stock_movements")
public class HexStockMovementEntity {

	@Id
	private UUID id;

	@Column(name = "batch_id", nullable = false)
	private UUID batchId;

	@Column(name = "product_id", nullable = false)
	private UUID productId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private MovementKind kind;

	@Column(name = "quantity_delta", nullable = false)
	private BigDecimal quantityDelta;

	@Column(name = "occurred_at", nullable = false)
	private Instant occurredAt;

	@Column(name = "cause_id")
	private UUID causeId;

	protected HexStockMovementEntity() {
	}

	public HexStockMovementEntity(UUID id, UUID batchId, UUID productId, MovementKind kind, BigDecimal quantityDelta,
			Instant occurredAt, UUID causeId) {
		this.id = id;
		this.batchId = batchId;
		this.productId = productId;
		this.kind = kind;
		this.quantityDelta = quantityDelta;
		this.occurredAt = occurredAt;
		this.causeId = causeId;
	}

	public UUID getId() {
		return id;
	}

	public UUID getBatchId() {
		return batchId;
	}

	public UUID getProductId() {
		return productId;
	}

	public MovementKind getKind() {
		return kind;
	}

	public BigDecimal getQuantityDelta() {
		return quantityDelta;
	}

	public Instant getOccurredAt() {
		return occurredAt;
	}

	public UUID getCauseId() {
		return causeId;
	}

}
