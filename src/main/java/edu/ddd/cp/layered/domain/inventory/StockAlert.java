package edu.ddd.cp.layered.domain.inventory;

import java.time.Instant;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Low-stock alert with the manager's decision. At most one OPEN alert exists per
 * product (enforced by the domain policy and by a partial unique index in PostgreSQL).
 */
@Entity(name = "LayeredStockAlert")
@Table(name = "stock_alerts")
public class StockAlert {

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

	protected StockAlert() {
	}

	private StockAlert(UUID id, UUID productId, Instant openedAt) {
		this.id = id;
		this.productId = productId;
		this.status = AlertStatus.OPEN;
		this.openedAt = openedAt;
	}

	public static StockAlert open(UUID id, UUID productId, Instant openedAt) {
		if (id == null || productId == null || openedAt == null) {
			throw new BusinessRuleException("Уведомление о дефиците заполнено не полностью");
		}
		return new StockAlert(id, productId, openedAt);
	}

	public void decide(AlertDecision decision, String comment) {
		if (status != AlertStatus.OPEN) {
			throw new BusinessRuleException("Решение можно сохранить только по открытому уведомлению");
		}
		if (decision == null) {
			throw new BusinessRuleException("Не выбрано решение по уведомлению");
		}
		String normalizedComment = comment == null ? null : comment.trim();
		if (normalizedComment != null && normalizedComment.isEmpty()) {
			normalizedComment = null;
		}
		if (decision == AlertDecision.DEFER && normalizedComment == null) {
			throw new BusinessRuleException("Для решения «Отложить» нужен комментарий");
		}
		this.decision = decision;
		this.decisionComment = normalizedComment;
		this.status = AlertStatus.DECIDED;
	}

	public void close(Instant now) {
		if (status == AlertStatus.CLOSED) {
			return;
		}
		this.status = AlertStatus.CLOSED;
		this.closedAt = now;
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
