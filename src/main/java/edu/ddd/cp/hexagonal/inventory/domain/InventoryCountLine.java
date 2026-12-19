package edu.ddd.cp.hexagonal.inventory.domain;

import java.math.BigDecimal;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;

/**
 * Inventory count line: snapshot of a batch quantity and product stock version, and
 * the counted quantity entered during the count.
 */
public final class InventoryCountLine {

	private final UUID id;

	private final UUID batchId;

	private final BigDecimal snapshotQty;

	private BigDecimal countedQty;

	private final int stockVersion;

	private InventoryCountLine(UUID id, UUID batchId, BigDecimal snapshotQty, BigDecimal countedQty,
			int stockVersion) {
		if (id == null || batchId == null) {
			throw new BusinessRuleException("Строка инвентаризации заполнена не полностью");
		}
		this.id = id;
		this.batchId = batchId;
		this.snapshotQty = snapshotQty;
		this.countedQty = countedQty;
		this.stockVersion = stockVersion;
	}

	public static InventoryCountLine snapshot(UUID id, UUID batchId, BigDecimal snapshotQty, int stockVersion) {
		BigDecimal normalized = Quantity.requireNonNegative(snapshotQty,
				"Снимок остатка не может быть отрицательным");
		return new InventoryCountLine(id, batchId, normalized, normalized, stockVersion);
	}

	public static InventoryCountLine restore(UUID id, UUID batchId, BigDecimal snapshotQty, BigDecimal countedQty,
			int stockVersion) {
		return new InventoryCountLine(id, batchId, Quantity.requireNonNegative(snapshotQty, "Снимок остатка не может быть отрицательным"),
				Quantity.requireNonNegative(countedQty, "Учтённое количество не может быть отрицательным"),
				stockVersion);
	}

	public void changeCountedTo(BigDecimal countedQuantity) {
		this.countedQty = Quantity.requireNonNegative(countedQuantity,
				"Учтённое количество не может быть отрицательным");
	}

	public BigDecimal adjustmentDelta() {
		return countedQty.subtract(snapshotQty);
	}

	public UUID id() {
		return id;
	}

	public UUID batchId() {
		return batchId;
	}

	public BigDecimal snapshotQty() {
		return snapshotQty;
	}

	public BigDecimal countedQty() {
		return countedQty;
	}

	public int stockVersion() {
		return stockVersion;
	}

}
