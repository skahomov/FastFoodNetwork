package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity(name = "HexProduct")
@Table(name = "products")
public class HexProductEntity {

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

	protected HexProductEntity() {
	}

	public HexProductEntity(UUID id, String name, String unit, BigDecimal criticalLevel, int stockVersion) {
		this.id = id;
		this.name = name;
		this.unit = unit;
		this.criticalLevel = criticalLevel;
		this.stockVersion = stockVersion;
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
