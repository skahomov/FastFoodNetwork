package edu.ddd.cp.hexagonal.inventory.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;

/**
 * Inventory count aggregate with snapshot lines. Supported transitions:
 * IN_PROGRESS -> APPLIED or IN_PROGRESS -> STALE. A completed count is immutable.
 */
public final class InventoryCount {

	private final UUID id;

	private final Instant createdAt;

	private final List<InventoryCountLine> lines;

	private InventoryCountStatus status;

	private Instant completedAt;

	private InventoryCount(UUID id, Instant createdAt, List<InventoryCountLine> lines) {
		if (id == null || createdAt == null) {
			throw new BusinessRuleException("Инвентаризация заполнена не полностью");
		}
		this.id = id;
		this.createdAt = createdAt;
		this.lines = new ArrayList<>(lines);
		this.status = InventoryCountStatus.IN_PROGRESS;
	}

	public static InventoryCount start(UUID id, Instant createdAt, List<InventoryCountLine> lines) {
		if (lines == null || lines.isEmpty()) {
			throw new BusinessRuleException("Нет партий для инвентаризации");
		}
		long distinctBatches = lines.stream().map(InventoryCountLine::batchId).distinct().count();
		if (distinctBatches != lines.size()) {
			throw new BusinessRuleException("В инвентаризации повторяется одна и та же партия");
		}
		return new InventoryCount(id, createdAt, lines);
	}

	public static InventoryCount restore(UUID id, Instant createdAt, Instant completedAt, InventoryCountStatus status,
			List<InventoryCountLine> lines) {
		InventoryCount count = new InventoryCount(id, createdAt, lines);
		count.status = status;
		count.completedAt = completedAt;
		return count;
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
			.filter(line -> line.batchId().equals(batchId))
			.findFirst()
			.orElseThrow(() -> new BusinessRuleException("Партия не входит в эту инвентаризацию"));
	}

	public UUID id() {
		return id;
	}

	public InventoryCountStatus status() {
		return status;
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Instant completedAt() {
		return completedAt;
	}

	public List<InventoryCountLine> lines() {
		return Collections.unmodifiableList(lines);
	}

}
