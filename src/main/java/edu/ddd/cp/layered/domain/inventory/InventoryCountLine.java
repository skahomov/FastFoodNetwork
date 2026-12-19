package edu.ddd.cp.layered.domain.inventory;

import java.math.BigDecimal;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Line of an inventory count: snapshot of the batch remaining quantity and the product
 * stock version at the moment the count was started, plus the counted quantity.
 */
@Entity(name = "LayeredInventoryCountLine")
@Table(name = "inventory_count_lines")
public class InventoryCountLine {

	@Id
	private UUID id;

	@Column(name = "batch_id", nullable = false)
	private UUID batchId;

	@Column(name = "snapshot_qty", nullable = false)
	private BigDecimal snapshotQty;

	@Column(name = "counted_qty", nullable = false)
	private BigDecimal countedQty;

	@Column(name = "stock_version", nullable = false)
	private int stockVersion;

	protected InventoryCountLine() {
	}

	private InventoryCountLine(UUID id, UUID batchId, BigDecimal snapshotQty, int stockVersion) {
		if (id == null || batchId == null) {
			throw new BusinessRuleException("Строка инвентаризации заполнена не полностью");
		}
		BigDecimal normalized = Quantity.requireNonNegative(snapshotQty, "Снимок остатка не может быть отрицательным");
		this.id = id;
		this.batchId = batchId;
		this.snapshotQty = normalized;
		this.countedQty = normalized;
		this.stockVersion = stockVersion;
	}

	public static InventoryCountLine snapshot(UUID id, UUID batchId, BigDecimal snapshotQty, int stockVersion) {
		return new InventoryCountLine(id, batchId, snapshotQty, stockVersion);
	}

	public void changeCountedTo(BigDecimal countedQuantity) {
		this.countedQty = Quantity.requireNonNegative(countedQuantity, "Учтённое количество не может быть отрицательным");
	}

	public BigDecimal adjustmentDelta() {
		return countedQty.subtract(snapshotQty);
	}

	public UUID getId() {
		return id;
	}

	public UUID getBatchId() {
		return batchId;
	}

	public BigDecimal getSnapshotQty() {
		return snapshotQty;
	}

	public BigDecimal getCountedQty() {
		return countedQty;
	}

	public int getStockVersion() {
		return stockVersion;
	}

}
