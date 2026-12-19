package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.domain.InventoryCountStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity(name = "HexInventoryCount")
@Table(name = "inventory_counts")
public class HexInventoryCountEntity {

	@Id
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private InventoryCountStatus status;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	@OneToMany(mappedBy = "count", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	private List<HexInventoryCountLineEntity> lines = new ArrayList<>();

	protected HexInventoryCountEntity() {
	}

	public HexInventoryCountEntity(UUID id, InventoryCountStatus status, Instant createdAt, Instant completedAt) {
		this.id = id;
		this.status = status;
		this.createdAt = createdAt;
		this.completedAt = completedAt;
	}

	public void addLine(HexInventoryCountLineEntity line) {
		line.attachTo(this);
		this.lines.add(line);
	}

	public UUID getId() {
		return id;
	}

	public InventoryCountStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getCompletedAt() {
		return completedAt;
	}

	public List<HexInventoryCountLineEntity> getLines() {
		return lines;
	}

}
