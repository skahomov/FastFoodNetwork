package edu.ddd.cp.layered.domain.orders;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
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
 * Customer order aggregate. It owns the composition of the draft, snapshots names and
 * prices when transferred to the kitchen, tracks per-line readiness and writes the
 * completion timestamp. Publishing the completion event is orchestrated by the
 * application service in the same transaction.
 */
@Entity(name = "LayeredCustomerOrder")
@Table(name = "customer_orders")
public class CustomerOrder {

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

	@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
	@JoinColumn(name = "order_id", nullable = false)
	private List<CustomerOrderLine> lines = new ArrayList<>();

	protected CustomerOrder() {
	}

	private CustomerOrder(UUID id, Instant now) {
		if (id == null || now == null) {
			throw new BusinessRuleException("Заказ должен иметь идентификатор и дату создания");
		}
		this.id = id;
		this.status = CustomerOrderStatus.DRAFT;
		this.totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);
		this.createdAt = now;
	}

	public static CustomerOrder draft(UUID id, Instant now) {
		return new CustomerOrder(id, now);
	}

	public void addLine(UUID lineId, UUID menuItemId, String name, BigDecimal price, int quantity) {
		ensureDraft("Изменять состав заказа можно только в черновике");
		boolean duplicate = lines.stream().anyMatch(line -> line.getMenuItemId().equals(menuItemId));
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
			MenuItemSnapshot snapshot = currentMenu != null ? currentMenu.get(line.getMenuItemId()) : null;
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
		if (status == CustomerOrderStatus.IN_PREPARATION && lines.stream().allMatch(CustomerOrderLine::isReady)) {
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
			.filter(line -> line.getId().equals(lineId))
			.findFirst()
			.orElseThrow(() -> new BusinessRuleException("Позиция заказа не найдена"));
	}

	private void recalculateTotal() {
		this.totalAmount = lines.stream()
			.map(CustomerOrderLine::getLineTotal)
			.reduce(BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY), BigDecimal::add);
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

	public List<CustomerOrderLine> getLines() {
		return Collections.unmodifiableList(lines);
	}

}
