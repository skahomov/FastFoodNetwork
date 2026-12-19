package edu.ddd.cp.layered.domain.inventory;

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
 * Journal record of a stock change. It is an audit trail, not an event-sourced model:
 * the current state lives in stock_batches.
 */
@Entity(name = "LayeredStockMovement")
@Table(name = "stock_movements")
public class StockMovement {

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

	protected StockMovement() {
	}

	private StockMovement(UUID id, UUID batchId, UUID productId, MovementKind kind, BigDecimal quantityDelta,
			Instant occurredAt, UUID causeId) {
		if (id == null || batchId == null || productId == null || occurredAt == null) {
			throw new BusinessRuleException("Движение запаса заполнено не полностью");
		}
		this.id = id;
		this.batchId = batchId;
		this.productId = productId;
		this.kind = kind;
		this.quantityDelta = quantityDelta;
		this.occurredAt = occurredAt;
		this.causeId = causeId;
	}

	public static StockMovement receipt(UUID id, UUID batchId, UUID productId, BigDecimal quantity, Instant occurredAt) {
		BigDecimal normalized = Quantity.requirePositive(quantity, "Количество поступления должно быть положительным");
		return new StockMovement(id, batchId, productId, MovementKind.RECEIPT, normalized, occurredAt, null);
	}

	public static StockMovement consumption(UUID id, UUID batchId, UUID productId, BigDecimal quantityTaken,
			Instant occurredAt, UUID causeId) {
		BigDecimal normalized = Quantity.requirePositive(quantityTaken, "Количество расхода должно быть положительным");
		return new StockMovement(id, batchId, productId, MovementKind.CONSUMPTION, normalized.negate(), occurredAt, causeId);
	}

	public static StockMovement expiryWriteOff(UUID id, UUID batchId, UUID productId, BigDecimal negativeDelta,
			Instant occurredAt) {
		BigDecimal normalized = Quantity.normalize(negativeDelta);
		if (normalized.signum() >= 0) {
			throw new BusinessRuleException("Списание просрочки должно уменьшать остаток");
		}
		return new StockMovement(id, batchId, productId, MovementKind.EXPIRY_WRITEOFF, normalized, occurredAt, null);
	}

	public static StockMovement inventoryAdjustment(UUID id, UUID batchId, UUID productId, BigDecimal delta,
			Instant occurredAt, UUID countId) {
		BigDecimal normalized = Quantity.normalize(delta);
		if (normalized.signum() == 0) {
			throw new BusinessRuleException("Корректировка инвентаризации не может быть нулевой");
		}
		return new StockMovement(id, batchId, productId, MovementKind.INVENTORY_ADJUSTMENT, normalized, occurredAt, countId);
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
