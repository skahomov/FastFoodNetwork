package edu.ddd.cp.hexagonal.inventory.domain;

import java.time.Instant;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;

/**
 * Low-stock alert aggregate: OPEN -> DECIDED (manager's decision) and any non-closed
 * state -> CLOSED when stock is replenished above the critical level.
 */
public final class StockAlert {

	private final UUID id;

	private final UUID productId;

	private final Instant openedAt;

	private AlertStatus status;

	private Instant closedAt;

	private AlertDecision decision;

	private String decisionComment;

	private StockAlert(UUID id, UUID productId, Instant openedAt, AlertStatus status, Instant closedAt,
			AlertDecision decision, String decisionComment) {
		this.id = id;
		this.productId = productId;
		this.openedAt = openedAt;
		this.status = status;
		this.closedAt = closedAt;
		this.decision = decision;
		this.decisionComment = decisionComment;
	}

	public static StockAlert open(UUID id, UUID productId, Instant openedAt) {
		if (id == null || productId == null || openedAt == null) {
			throw new BusinessRuleException("Уведомление о дефиците заполнено не полностью");
		}
		return new StockAlert(id, productId, openedAt, AlertStatus.OPEN, null, null, null);
	}

	public static StockAlert restore(UUID id, UUID productId, AlertStatus status, Instant openedAt, Instant closedAt,
			AlertDecision decision, String decisionComment) {
		return new StockAlert(id, productId, openedAt, status, closedAt, decision, decisionComment);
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

	public UUID id() {
		return id;
	}

	public UUID productId() {
		return productId;
	}

	public AlertStatus status() {
		return status;
	}

	public Instant openedAt() {
		return openedAt;
	}

	public Instant closedAt() {
		return closedAt;
	}

	public AlertDecision decision() {
		return decision;
	}

	public String decisionComment() {
		return decisionComment;
	}

}
