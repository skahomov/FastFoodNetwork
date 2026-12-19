package edu.ddd.cp.layered.domain.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Product reference row as seen by Inventory: critical level and the optimistic
 * version of its stock. The stock_version is incremented on every stock change and
 * is used to detect stale inventory counts. The product row is also the lock root
 * for all stock operations on that product.
 */
@Entity(name = "LayeredProduct")
@Table(name = "products")
public class Product {

	@Id
	private UUID id;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false)
	private String unit;

	@Column(name = "critical_level", nullable = false)
	private BigDecimal criticalLevel;

	@Column(name = "stock_version", nullable = false)
	private int stockVersion;

	@Column(name = "created_at", nullable = false, insertable = false, updatable = false)
	private Instant createdAt;

	protected Product() {
	}

	public Product(UUID id, String name, String unit, BigDecimal criticalLevel, int stockVersion) {
		this.id = id;
		this.name = name;
		this.unit = unit;
		this.criticalLevel = criticalLevel;
		this.stockVersion = stockVersion;
	}

	public boolean isCriticalAt(BigDecimal available) {
		return available.compareTo(criticalLevel) <= 0;
	}

	public void registerStockChange() {
		this.stockVersion++;
	}

	public void ensureVersion(int expectedVersion) {
		if (this.stockVersion != expectedVersion) {
			throw new StaleInventoryCountException(
					"Запас продукта «" + name + "» изменился после подсчёта: требуется пересчёт");
		}
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public String getUnit() {
		return unit;
	}

	public BigDecimal getCriticalLevel() {
		return criticalLevel;
	}

	public int getStockVersion() {
		return stockVersion;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
