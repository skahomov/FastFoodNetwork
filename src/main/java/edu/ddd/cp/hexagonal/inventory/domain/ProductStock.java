package edu.ddd.cp.hexagonal.inventory.domain;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Product as known by the Inventory domain: reference attributes, critical level and
 * the stock version used to detect stale inventory counts.
 */
public final class ProductStock {

	private final UUID id;

	private final String name;

	private final String unit;

	private final BigDecimal criticalLevel;

	private int stockVersion;

	public ProductStock(UUID id, String name, String unit, BigDecimal criticalLevel, int stockVersion) {
		this.id = Objects.requireNonNull(id, "id");
		this.name = Objects.requireNonNull(name, "name");
		this.unit = Objects.requireNonNull(unit, "unit");
		this.criticalLevel = Objects.requireNonNull(criticalLevel, "criticalLevel");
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

	public UUID id() {
		return id;
	}

	public String name() {
		return name;
	}

	public String unit() {
		return unit;
	}

	public BigDecimal criticalLevel() {
		return criticalLevel;
	}

	public int stockVersion() {
		return stockVersion;
	}

}
