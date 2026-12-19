package edu.ddd.cp.hexagonal.purchasing.domain;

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

/**
 * Purchase order aggregate. It owns lifecycle transitions and the inspection of its
 * lines. The composition can be changed only in DRAFT; after SENT it is frozen.
 */
public final class PurchaseOrder {

	private final UUID id;

	private final UUID supplierId;

	private PurchaseOrderStatus status;

	private final Instant createdAt;

	private Instant updatedAt;

	private final List<PurchaseOrderLine> lines;

	private PurchaseOrder(UUID id, UUID supplierId, PurchaseOrderStatus status, Instant createdAt, Instant updatedAt,
			List<PurchaseOrderLine> lines) {
		this.id = id;
		this.supplierId = supplierId;
		this.status = status;
		this.createdAt = createdAt;
		this.updatedAt = updatedAt;
		this.lines = new ArrayList<>(lines);
	}

	public static PurchaseOrder draft(UUID id, UUID supplierId, Instant now) {
		if (id == null || supplierId == null || now == null) {
			throw new BusinessRuleException("Заказ поставщику должен иметь идентификатор, поставщика и дату создания");
		}
		return new PurchaseOrder(id, supplierId, PurchaseOrderStatus.DRAFT, now, now, List.of());
	}

	public static PurchaseOrder restore(UUID id, UUID supplierId, PurchaseOrderStatus status, Instant createdAt,
			Instant updatedAt, List<PurchaseOrderLine> lines) {
		return new PurchaseOrder(id, supplierId, status, createdAt, updatedAt, lines);
	}

	public void addLine(UUID lineId, UUID productId, BigDecimal quantity) {
		ensureDraft("Изменять состав заказа можно только в черновике");
		boolean duplicate = lines.stream().anyMatch(line -> line.productId().equals(productId));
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
			lineIds.add(line.id());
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
			PurchaseOrderLineDecision decision = decisions.get(line.id());
			if (!line.isNew()) {
				boolean currentAccepted = line.status() == PurchaseOrderLineStatus.ACCEPTED;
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
			PurchaseOrderLineDecision decision = decisions.get(line.id());
			if (decision.accepted()) {
				line.accept(now);
			}
			else {
				line.reject(decision.rejectionReason(), now);
			}
			changed = true;
		}

		if (status == PurchaseOrderStatus.ARRIVED && lines.stream().noneMatch(PurchaseOrderLine::isNew)) {
			boolean anyAccepted = lines.stream().anyMatch(line -> line.status() == PurchaseOrderLineStatus.ACCEPTED);
			boolean anyRejected = lines.stream().anyMatch(line -> line.status() == PurchaseOrderLineStatus.REJECTED);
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

		return lines.stream().filter(line -> line.status() == PurchaseOrderLineStatus.ACCEPTED).toList();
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
			.filter(line -> line.id().equals(lineId))
			.findFirst()
			.orElseThrow(() -> new BusinessRuleException("Строка заказа не найдена"));
	}

	public UUID id() {
		return id;
	}

	public UUID supplierId() {
		return supplierId;
	}

	public PurchaseOrderStatus status() {
		return status;
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Instant updatedAt() {
		return updatedAt;
	}

	public List<PurchaseOrderLine> lines() {
		return Collections.unmodifiableList(lines);
	}

}
