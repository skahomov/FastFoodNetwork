package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity;

import java.time.Instant;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.domain.AlertDecision;
import edu.ddd.cp.hexagonal.inventory.domain.AlertStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity(name = "HexStockAlert")
@Table(name = "stock_alerts")
public class HexStockAlertEntity {

	@Id
	private UUID id;

	@Column(name = "product_id", nullable = false)
	private UUID productId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private AlertStatus status;

	@Column(name = "opened_at", nullable = false)
	private Instant openedAt;

	@Column(name = "closed_at")
	private Instant closedAt;

	@Enumerated(EnumType.STRING)
	@Column
	private AlertDecision decision;

	@Column(name = "decision_comment")
	private String decisionComment;

	protected HexStockAlertEntity() {
	}

	public HexStockAlertEntity(UUID id, UUID productId, AlertStatus status, Instant openedAt, Instant closedAt,
			AlertDecision decision, String decisionComment) {
		this.id = id;
		this.productId = productId;
		this.status = status;
		this.openedAt = openedAt;
		this.closedAt = closedAt;
		this.decision = decision;
		this.decisionComment = decisionComment;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProductId() {
		return productId;
	}

	public AlertStatus getStatus() {
		return status;
	}

	public Instant getOpenedAt() {
		return openedAt;
	}

	public Instant getClosedAt() {
		return closedAt;
	}

	public AlertDecision getDecision() {
		return decision;
	}

	public String getDecisionComment() {
		return decisionComment;
	}

}
