package edu.ddd.cp.hexagonal.orders.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;

/**
 * Customer order aggregate. It owns the composition of the draft, snapshots names and
 * prices when transferred to the kitchen, tracks per-line readiness and writes the
 * completion timestamp. Publishing the completion event is orchestrated by the
 * application service in the same transaction.
 */
public final class CustomerOrder {

	private final UUID id;

	private CustomerOrderStatus status;

	private BigDecimal totalAmount;

	private final Instant createdAt;

	private Instant placedAt;

	private Instant startedAt;

	private Instant readyAt;

	private Instant completedAt;

	private final List<CustomerOrderLine> lines;

	private CustomerOrder(UUID id, CustomerOrderStatus status, BigDecimal totalAmount, Instant createdAt,
			Instant placedAt, Instant startedAt, Instant readyAt, Instant completedAt, List<CustomerOrderLine> lines) {
		this.id = id;
		this.status = status;
		this.totalAmount = totalAmount;
		this.createdAt = createdAt;
		this.placedAt = placedAt;
		this.startedAt = startedAt;
		this.readyAt = readyAt;
		this.completedAt = completedAt;
		this.lines = new ArrayList<>(lines);
	}

	public static CustomerOrder draft(UUID id, Instant now) {
		if (id == null || now == null) {
			throw new BusinessRuleException("Заказ должен иметь идентификатор и дату создания");
		}
		return new CustomerOrder(id, CustomerOrderStatus.DRAFT,
				BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY), now, null, null, null, null, List.of());
	}

	public static CustomerOrder restore(UUID id, CustomerOrderStatus status, BigDecimal totalAmount, Instant createdAt,
			Instant placedAt, Instant startedAt, Instant readyAt, Instant completedAt, List<CustomerOrderLine> lines) {
		return new CustomerOrder(id, status, totalAmount, createdAt, placedAt, startedAt, readyAt, completedAt, lines);
	}

	public void addLine(UUID lineId, UUID menuItemId, String name, BigDecimal price, int quantity) {
		ensureDraft("Изменять состав заказа можно только в черновике");
		boolean duplicate = lines.stream().anyMatch(line -> line.menuItemId().equals(menuItemId));
		if (duplicate) {
			throw new BusinessRuleException("Эта позиция меню уже добавлена в заказ");
		}
		lines.add(CustomerOrderLine.create(lineId, menuItemId, name, price, quantity));
		recalculateTotal();
	}

	public void changeLineQuantity(UUID lineId, int quantity) {
		ensureDraft("Изменять состав заказа можно только в черновике");
		findLine(lineId).changeQuantity(quantity);
		recalculateTotal();
	}

	public void removeLine(UUID lineId) {
		ensureDraft("Изменять состав заказа можно только в черновике");
		lines.remove(findLine(lineId));
		recalculateTotal();
	}

	/**
	 * Transfers the order to the kitchen, re-fixing names and prices from the current
	 * menu. Empty drafts cannot be placed.
	 */
	public void place(Map<UUID, MenuItemSnapshot> currentMenu, Instant now) {
		ensureDraft("Передать на кухню можно только черновик заказа");
		if (lines.isEmpty()) {
			throw new BusinessRuleException("Нельзя передать на кухню пустой заказ");
		}
		for (CustomerOrderLine line : lines) {
			MenuItemSnapshot snapshot = currentMenu != null ? currentMenu.get(line.menuItemId()) : null;
			if (snapshot == null) {
				throw new BusinessRuleException("Позиция меню не найдена в справочнике");
			}
			line.refix(snapshot.name(), snapshot.price());
		}
		recalculateTotal();
		this.status = CustomerOrderStatus.PLACED;
		this.placedAt = now;
	}

	public void startPreparation(Instant now) {
		if (status != CustomerOrderStatus.PLACED) {
			throw new BusinessRuleException("Начать приготовление можно только для переданного на кухню заказа");
		}
		this.status = CustomerOrderStatus.IN_PREPARATION;
		this.startedAt = now;
	}

	public void markLineReady(UUID lineId, Instant now) {
		if (status != CustomerOrderStatus.IN_PREPARATION && status != CustomerOrderStatus.READY) {
			throw new BusinessRuleException("Отмечать готовность позиций можно только во время приготовления");
		}
		CustomerOrderLine line = findLine(lineId);
		line.markReady();
		if (status == CustomerOrderStatus.IN_PREPARATION && lines.stream().allMatch(CustomerOrderLine::ready)) {
			this.status = CustomerOrderStatus.READY;
			this.readyAt = now;
		}
	}

	/**
	 * Hands the order out. Returns true only on the first transition to COMPLETED so
	 * the application service publishes exactly one outbox event; repeating the call
	 * on an already completed order is idempotent.
	 */
	public boolean complete(Instant now) {
		if (status == CustomerOrderStatus.COMPLETED) {
			return false;
		}
		if (status != CustomerOrderStatus.READY) {
			throw new BusinessRuleException("Выдать можно только готовый заказ");
		}
		this.status = CustomerOrderStatus.COMPLETED;
		this.completedAt = now;
		return true;
	}

	public void cancel(Instant now) {
		if (status != CustomerOrderStatus.DRAFT && status != CustomerOrderStatus.PLACED) {
			throw new BusinessRuleException("Отмена возможна только до начала приготовления");
		}
		this.status = CustomerOrderStatus.CANCELLED;
	}

	private void ensureDraft(String message) {
		if (status != CustomerOrderStatus.DRAFT) {
			throw new BusinessRuleException(message);
		}
	}

	private CustomerOrderLine findLine(UUID lineId) {
		return lines.stream()
			.filter(line -> line.id().equals(lineId))
			.findFirst()
			.orElseThrow(() -> new BusinessRuleException("Позиция заказа не найдена"));
	}

	private void recalculateTotal() {
		this.totalAmount = lines.stream()
			.map(CustomerOrderLine::lineTotal)
			.reduce(BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY), BigDecimal::add);
	}

	public UUID id() {
		return id;
	}

	public CustomerOrderStatus status() {
		return status;
	}

	public BigDecimal totalAmount() {
		return totalAmount;
	}

	public Instant createdAt() {
		return createdAt;
	}

	public Instant placedAt() {
		return placedAt;
	}

	public Instant startedAt() {
		return startedAt;
	}

	public Instant readyAt() {
		return readyAt;
	}

	public Instant completedAt() {
		return completedAt;
	}

	public List<CustomerOrderLine> lines() {
		return Collections.unmodifiableList(lines);
	}

}
