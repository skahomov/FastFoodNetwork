package edu.ddd.cp.layered.domain.purchasing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 * Purchase order aggregate. It owns lifecycle transitions and the inspection of its
 * lines. The composition can be changed only in DRAFT; after SENT it is frozen.
 */
@Entity(name = "LayeredPurchaseOrder")
@Table(name = "purchase_orders")
public class PurchaseOrder {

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

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	@JoinColumn(name = "purchase_order_id", nullable = false)
	private List<PurchaseOrderLine> lines = new ArrayList<>();

	protected PurchaseOrder() {
	}

	private PurchaseOrder(UUID id, UUID supplierId, Instant now) {
		if (id == null || supplierId == null || now == null) {
			throw new BusinessRuleException("Заказ поставщику должен иметь идентификатор, поставщика и дату создания");
		}
		this.id = id;
		this.supplierId = supplierId;
		this.status = PurchaseOrderStatus.DRAFT;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public static PurchaseOrder draft(UUID id, UUID supplierId, Instant now) {
		return new PurchaseOrder(id, supplierId, now);
	}

	public void addLine(UUID lineId, UUID productId, BigDecimal quantity) {
		ensureDraft("Изменять состав заказа можно только в черновике");
		boolean duplicate = lines.stream().anyMatch(line -> line.getProductId().equals(productId));
		if (duplicate) {
			throw new BusinessRuleException("Продукт уже добавлен в этот заказ");
		}
		lines.add(PurchaseOrderLine.create(lineId, productId, quantity));
	}

	public void removeLine(UUID lineId) {
		ensureDraft("Изменять состав заказа можно только в черновике");
		PurchaseOrderLine line = findLine(lineId);
		lines.remove(line);
	}

	public void send(Instant now) {
		if (status != PurchaseOrderStatus.DRAFT) {
			throw new BusinessRuleException("Отправить поставщику можно только черновик заказа");
		}
		if (lines.isEmpty()) {
			throw new BusinessRuleException("Нельзя отправить пустой заказ поставщику");
		}
		this.status = PurchaseOrderStatus.SENT;
		this.updatedAt = now;
	}

	public void confirm(Instant now) {
		requireStatus(PurchaseOrderStatus.SENT, "Подтвердить можно только отправленный заказ");
		this.status = PurchaseOrderStatus.CONFIRMED;
		this.updatedAt = now;
	}

	public void reject(Instant now) {
		if (status != PurchaseOrderStatus.SENT && status != PurchaseOrderStatus.CONFIRMED) {
			throw new BusinessRuleException("Отказ поставщика возможен только до отгрузки заказа");
		}
		this.status = PurchaseOrderStatus.REJECTED;
		this.updatedAt = now;
	}

	public void ship(Instant now) {
		requireStatus(PurchaseOrderStatus.CONFIRMED, "Отгрузить можно только подтверждённый заказ");
		this.status = PurchaseOrderStatus.SHIPPED;
		this.updatedAt = now;
	}

	public void arrive(Instant now) {
		requireStatus(PurchaseOrderStatus.SHIPPED, "Зарегистрировать прибытие можно только для отгруженного заказа");
		this.status = PurchaseOrderStatus.ARRIVED;
		this.updatedAt = now;
	}

	/**
	 * Applies inspection decisions to every line and finalizes the order status.
	 * Repeating the same decisions on an already inspected order is idempotent;
	 * changing a decision of an inspected line is rejected. Returns all accepted lines
	 * so the application service can create inventory receipts.
	 */
	public List<PurchaseOrderLine> inspect(Map<UUID, PurchaseOrderLineDecision> decisions, Instant now) {
		if (decisions == null || decisions.isEmpty()) {
			throw new BusinessRuleException("Приёмка требует решения по каждой строке заказа");
		}
		boolean repeatable = status == PurchaseOrderStatus.ARRIVED
				|| (status.isInspectionFinished() && lines.stream().noneMatch(PurchaseOrderLine::isNew));
		if (!repeatable) {
			throw new BusinessRuleException("Приёмка возможна только для заказа в статусе ARRIVED");
		}

		Set<UUID> lineIds = new LinkedHashSet<>();
		for (PurchaseOrderLine line : lines) {
			lineIds.add(line.getId());
		}
		if (!lineIds.equals(decisions.keySet())) {
			for (UUID lineId : decisions.keySet()) {
				if (!lineIds.contains(lineId)) {
					throw new BusinessRuleException("Строка заказа не найдена: " + lineId);
				}
			}
			throw new BusinessRuleException("Примите решение по каждой строке заказа");
		}

		// Validate every line before mutating anything so a failed inspection stays atomic.
		for (PurchaseOrderLine line : lines) {
			PurchaseOrderLineDecision decision = decisions.get(line.getId());
			if (!line.isNew()) {
				boolean currentAccepted = line.getStatus() == PurchaseOrderLineStatus.ACCEPTED;
				if (currentAccepted != decision.accepted()) {
					throw new BusinessRuleException("Решение по строке уже принято и не может быть изменено");
				}
			}
			else if (status != PurchaseOrderStatus.ARRIVED) {
				throw new BusinessRuleException("Приёмка возможна только для заказа в статусе ARRIVED");
			}
		}

		boolean changed = false;
		for (PurchaseOrderLine line : lines) {
			if (!line.isNew()) {
				continue;
			}
			PurchaseOrderLineDecision decision = decisions.get(line.getId());
			if (decision.accepted()) {
				line.accept(now);
			}
			else {
				line.reject(decision.rejectionReason(), now);
			}
			changed = true;
		}

		if (status == PurchaseOrderStatus.ARRIVED && lines.stream().noneMatch(PurchaseOrderLine::isNew)) {
			boolean anyAccepted = lines.stream().anyMatch(line -> line.getStatus() == PurchaseOrderLineStatus.ACCEPTED);
			boolean anyRejected = lines.stream().anyMatch(line -> line.getStatus() == PurchaseOrderLineStatus.REJECTED);
			if (anyAccepted && anyRejected) {
				this.status = PurchaseOrderStatus.ACCEPTED_WITH_RETURN;
			}
			else if (anyAccepted) {
				this.status = PurchaseOrderStatus.ACCEPTED;
			}
			else {
				this.status = PurchaseOrderStatus.RETURNED;
			}
			changed = true;
		}
		if (changed) {
			this.updatedAt = now;
		}

		return lines.stream()
			.filter(line -> line.getStatus() == PurchaseOrderLineStatus.ACCEPTED)
			.toList();
	}

	private void ensureDraft(String message) {
		if (status != PurchaseOrderStatus.DRAFT) {
			throw new BusinessRuleException(message);
		}
	}

	private void requireStatus(PurchaseOrderStatus expected, String message) {
		if (status != expected) {
			throw new BusinessRuleException(message);
		}
	}

	private PurchaseOrderLine findLine(UUID lineId) {
		return lines.stream()
			.filter(line -> line.getId().equals(lineId))
			.findFirst()
			.orElseThrow(() -> new BusinessRuleException("Строка заказа не найдена"));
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

	public List<PurchaseOrderLine> getLines() {
		return Collections.unmodifiableList(lines);
	}

}
