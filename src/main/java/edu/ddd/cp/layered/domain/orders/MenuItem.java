package edu.ddd.cp.layered.domain.orders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Read-only menu reference row used by the Orders context.
 */
@Entity(name = "LayeredMenuItem")
@Table(name = "menu_items")
public class MenuItem {

	@Id
	private UUID id;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false)
	private BigDecimal price;

	@Column(name = "created_at", nullable = false, insertable = false, updatable = false)
	private Instant createdAt;

	protected MenuItem() {
	}

	public MenuItemSnapshot snapshot() {
		return new MenuItemSnapshot(id, name, price);
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public BigDecimal getPrice() {
		return price;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
