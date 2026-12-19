package edu.ddd.cp.hexagonal.inventory.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;

/**
 * Immutable stock movement journal record (audit trail, not event sourcing).
 */
public final class StockMovement {

	private final UUID id;

	private final UUID batchId;

	private final UUID productId;

	private final MovementKind kind;

	private final BigDecimal quantityDelta;

	private final Instant occurredAt;

	private final UUID causeId;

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

	public static StockMovement receipt(UUID id, UUID batchId, UUID productId, BigDecimal quantity,
			Instant occurredAt) {
		BigDecimal normalized = Quantity.requirePositive(quantity, "Количество поступления должно быть положительным");
		return new StockMovement(id, batchId, productId, MovementKind.RECEIPT, normalized, occurredAt, null);
	}

	public static StockMovement consumption(UUID id, UUID batchId, UUID productId, BigDecimal quantityTaken,
			Instant occurredAt, UUID causeId) {
		BigDecimal normalized = Quantity.requirePositive(quantityTaken, "Количество расхода должно быть положительным");
		return new StockMovement(id, batchId, productId, MovementKind.CONSUMPTION, normalized.negate(), occurredAt,
				causeId);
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
		return new StockMovement(id, batchId, productId, MovementKind.INVENTORY_ADJUSTMENT, normalized, occurredAt,
				countId);
	}

	public static StockMovement restore(UUID id, UUID batchId, UUID productId, MovementKind kind,
			BigDecimal quantityDelta, Instant occurredAt, UUID causeId) {
		return new StockMovement(id, batchId, productId, kind, quantityDelta, occurredAt, causeId);
	}

	public UUID id() {
		return id;
	}

	public UUID batchId() {
		return batchId;
	}

	public UUID productId() {
		return productId;
	}

	public MovementKind kind() {
		return kind;
	}

	public BigDecimal quantityDelta() {
		return quantityDelta;
	}

	public Instant occurredAt() {
		return occurredAt;
	}

	public UUID causeId() {
		return causeId;
	}

}
