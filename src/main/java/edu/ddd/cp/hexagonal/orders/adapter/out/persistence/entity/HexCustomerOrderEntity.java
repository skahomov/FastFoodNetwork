package edu.ddd.cp.hexagonal.orders.adapter.out.persistence.entity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.hexagonal.orders.domain.CustomerOrderStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity(name = "HexCustomerOrder")
@Table(name = "customer_orders")
public class HexCustomerOrderEntity {

	@Id
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CustomerOrderStatus status;

	@Column(name = "total_amount", nullable = false)
	private BigDecimal totalAmount;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "placed_at")
	private Instant placedAt;

	@Column(name = "started_at")
	private Instant startedAt;

	@Column(name = "ready_at")
	private Instant readyAt;

	@Column(name = "completed_at")
	private Instant completedAt;

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	private List<HexCustomerOrderLineEntity> lines = new ArrayList<>();

	protected HexCustomerOrderEntity() {
	}

	public HexCustomerOrderEntity(UUID id, CustomerOrderStatus status, BigDecimal totalAmount, Instant createdAt,
			Instant placedAt, Instant startedAt, Instant readyAt, Instant completedAt) {
		this.id = id;
		this.status = status;
		this.totalAmount = totalAmount;
		this.createdAt = createdAt;
		this.placedAt = placedAt;
		this.startedAt = startedAt;
		this.readyAt = readyAt;
		this.completedAt = completedAt;
	}

	public void addLine(HexCustomerOrderLineEntity line) {
		line.attachTo(this);
		this.lines.add(line);
	}

	public void updateFrom(CustomerOrderStatus status, BigDecimal totalAmount, Instant placedAt, Instant startedAt,
			Instant readyAt, Instant completedAt) {
		this.status = status;
		this.totalAmount = totalAmount;
		this.placedAt = placedAt;
		this.startedAt = startedAt;
		this.readyAt = readyAt;
		this.completedAt = completedAt;
	}

	public void syncLines(List<HexCustomerOrderLineEntity> desired) {
		Map<UUID, HexCustomerOrderLineEntity> existingById = new LinkedHashMap<>();
		for (HexCustomerOrderLineEntity line : lines) {
			existingById.put(line.getId(), line);
		}
		List<HexCustomerOrderLineEntity> result = new ArrayList<>();
		for (HexCustomerOrderLineEntity target : desired) {
			HexCustomerOrderLineEntity existing = existingById.remove(target.getId());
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

	public CustomerOrderStatus getStatus() {
		return status;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getPlacedAt() {
		return placedAt;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getReadyAt() {
		return readyAt;
	}

	public Instant getCompletedAt() {
		return completedAt;
	}

	public List<HexCustomerOrderLineEntity> getLines() {
		return lines;
	}

}
