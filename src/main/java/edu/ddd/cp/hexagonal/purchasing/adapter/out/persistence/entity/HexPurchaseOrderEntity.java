package edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrderStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity(name = "HexPurchaseOrder")
@Table(name = "purchase_orders")
public class HexPurchaseOrderEntity {

	@Id
	private UUID id;

	@Column(name = "supplier_id", nullable = false)
	private UUID supplierId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private PurchaseOrderStatus status;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@OneToMany(mappedBy = "purchaseOrder", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	private List<HexPurchaseOrderLineEntity> lines = new ArrayList<>();

	protected HexPurchaseOrderEntity() {
	}

	public HexPurchaseOrderEntity(UUID id, UUID supplierId, PurchaseOrderStatus status, Instant createdAt,
			Instant updatedAt) {
		this.id = id;
		this.supplierId = supplierId;
		this.status = status;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
	}

	public void addLine(HexPurchaseOrderLineEntity line) {
		line.attachTo(this);
		this.lines.add(line);
	}

	public void updateFrom(UUID supplierId, PurchaseOrderStatus status, Instant createdAt, Instant updatedAt) {
		this.supplierId = supplierId;
		this.status = status;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
	}

	/**
	 * Synchronizes lines in place so Hibernate can merge updates, inserts and orphan
	 * removals (a line removed in DRAFT) without duplicate-key churn.
	 */
	public void syncLines(List<HexPurchaseOrderLineEntity> desired) {
		Map<UUID, HexPurchaseOrderLineEntity> existingById = new LinkedHashMap<>();
		for (HexPurchaseOrderLineEntity line : lines) {
			existingById.put(line.getId(), line);
		}
		List<HexPurchaseOrderLineEntity> result = new ArrayList<>();
		for (HexPurchaseOrderLineEntity target : desired) {
			HexPurchaseOrderLineEntity existing = existingById.remove(target.getId());
			if (existing != null) {
				existing.updateFrom(target);
				result.add(existing);
			}
			else {
				target.attachTo(this);
				result.add(target);
			}
		}
		lines.clear();
		lines.addAll(result);
	}

	public UUID getId() {
		return id;
	}

	public UUID getSupplierId() {
		return supplierId;
	}

	public PurchaseOrderStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public List<HexPurchaseOrderLineEntity> getLines() {
		return lines;
	}

}
