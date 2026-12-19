package edu.ddd.cp.layered.domain.inventory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Inventory count aggregate. It records a snapshot of batches and product stock
 * versions. Applying is allowed only once and only while every product's stock
 * version still matches the snapshot; otherwise the count becomes STALE.
 */
@Entity(name = "LayeredInventoryCount")
@Table(name = "inventory_counts")
public class InventoryCount {

	@Id
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private InventoryCountStatus status;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	@JoinColumn(name = "count_id", nullable = false)
	private List<InventoryCountLine> lines = new ArrayList<>();

	protected InventoryCount() {
	}

	private InventoryCount(UUID id, Instant createdAt, List<InventoryCountLine> lines) {
		if (id == null || createdAt == null) {
			throw new BusinessRuleException("Инвентаризация заполнена не полностью");
		}
		this.id = id;
		this.status = InventoryCountStatus.IN_PROGRESS;
		this.createdAt = createdAt;
		this.lines.addAll(lines);
	}

	public static InventoryCount start(UUID id, Instant createdAt, List<InventoryCountLine> lines) {
		if (lines == null || lines.isEmpty()) {
			throw new BusinessRuleException("Нет партий для инвентаризации");
		}
		long distinctBatches = lines.stream().map(InventoryCountLine::getBatchId).distinct().count();
		if (distinctBatches != lines.size()) {
			throw new BusinessRuleException("В инвентаризации повторяется одна и та же партия");
		}
		return new InventoryCount(id, createdAt, lines);
	}

	public void ensureInProgress() {
		if (status != InventoryCountStatus.IN_PROGRESS) {
			throw new BusinessRuleException("Инвентаризация уже завершена и не может быть изменена");
		}
	}

	public void markStale(Instant now) {
		ensureInProgress();
		this.status = InventoryCountStatus.STALE;
		this.completedAt = now;
	}

	public void markApplied(Instant now) {
		ensureInProgress();
		this.status = InventoryCountStatus.APPLIED;
		this.completedAt = now;
	}

	public InventoryCountLine lineForBatch(UUID batchId) {
		return lines.stream()
			.filter(line -> line.getBatchId().equals(batchId))
			.findFirst()
			.orElseThrow(() -> new BusinessRuleException("Партия не входит в эту инвентаризацию"));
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

	public List<InventoryCountLine> getLines() {
		return Collections.unmodifiableList(lines);
	}

}
