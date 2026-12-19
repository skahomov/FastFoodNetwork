package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity(name = "HexInventoryCountLine")
@Table(name = "inventory_count_lines")
public class HexInventoryCountLineEntity {

	@Id
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "count_id", nullable = false)
	private HexInventoryCountEntity count;

	@Column(name = "batch_id", nullable = false)
	private UUID batchId;

	@Column(name = "snapshot_qty", nullable = false)
	private BigDecimal snapshotQty;

	@Column(name = "counted_qty", nullable = false)
	private BigDecimal countedQty;

	@Column(name = "stock_version", nullable = false)
	private int stockVersion;

	protected HexInventoryCountLineEntity() {
	}

	public HexInventoryCountLineEntity(UUID id, UUID batchId, BigDecimal snapshotQty, BigDecimal countedQty,
			int stockVersion) {
		this.id = id;
		this.batchId = batchId;
		this.snapshotQty = snapshotQty;
		this.countedQty = countedQty;
		this.stockVersion = stockVersion;
	}

	void attachTo(HexInventoryCountEntity count) {
		this.count = count;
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
