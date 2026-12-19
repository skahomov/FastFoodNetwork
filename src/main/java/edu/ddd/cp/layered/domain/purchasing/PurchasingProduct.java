package edu.ddd.cp.layered.domain.purchasing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Read-only product reference row used by the Purchasing context for order lines
 * and UI labels. Inventory owns the stock state of the product.
 */
@Entity(name = "LayeredPurchasingProduct")
@Table(name = "products")
public class PurchasingProduct {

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

	protected PurchasingProduct() {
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
