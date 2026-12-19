package edu.ddd.cp.layered.domain.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A batch of stock. Remaining quantity is reduced by consumption and write-offs and
 * replaced by an inventory adjustment. Expiry date is inclusive: a batch is usable on
 * its expiry day and expired starting the next restaurant day.
 */
@Entity(name = "LayeredStockBatch")
@Table(name = "stock_batches")
public class StockBatch {

	@Id
	private UUID id;

	@Column(name = "product_id", nullable = false)
	private UUID productId;

	@Column(name = "purchase_order_line_id")
	private UUID purchaseOrderLineId;

	@Column(name = "quantity_received", nullable = false)
	private BigDecimal quantityReceived;

	@Column(name = "quantity_remaining", nullable = false)
	private BigDecimal quantityRemaining;

	@Column(name = "expiry_date", nullable = false)
	private LocalDate expiryDate;

	@Column(name = "received_at", nullable = false)
	private Instant receivedAt;

	protected StockBatch() {
	}

	private StockBatch(UUID id, UUID productId, UUID purchaseOrderLineId, BigDecimal quantity,
			LocalDate expiryDate, Instant receivedAt) {
		if (id == null || productId == null) {
			throw new BusinessRuleException("Партия должна быть привязана к продукту");
		}
		if (expiryDate == null || receivedAt == null) {
			throw new BusinessRuleException("Для партии не заданы срок годности или дата поступления");
		}
		BigDecimal normalized = Quantity.requirePositive(quantity, "Количество поступления должно быть положительным");
		this.id = id;
		this.productId = productId;
		this.purchaseOrderLineId = purchaseOrderLineId;
		this.quantityReceived = normalized;
		this.quantityRemaining = normalized;
		this.expiryDate = expiryDate;
		this.receivedAt = receivedAt;
	}

	public static StockBatch receive(UUID id, UUID productId, UUID purchaseOrderLineId, BigDecimal quantity,
			LocalDate expiryDate, Instant receivedAt) {
		return new StockBatch(id, productId, purchaseOrderLineId, quantity, expiryDate, receivedAt);
	}

	public static StockBatch restore(UUID id, UUID productId, UUID purchaseOrderLineId, BigDecimal quantityReceived,
			BigDecimal quantityRemaining, LocalDate expiryDate, Instant receivedAt) {
		StockBatch batch = new StockBatch(id, productId, purchaseOrderLineId, quantityReceived, expiryDate, receivedAt);
		batch.quantityRemaining = Quantity.requireNonNegative(quantityRemaining, "Остаток партии не может быть отрицательным");
		return batch;
	}

	public boolean isExpired(LocalDate today) {
		return expiryDate.isBefore(today);
	}

	public boolean isAvailable(LocalDate today) {
		return quantityRemaining.signum() > 0 && !isExpired(today);
	}

	/**
	 * Consumes part of the batch. Caller (FEFO allocation) must check availability first.
	 */
	public void consume(BigDecimal quantity) {
		BigDecimal normalized = Quantity.requirePositive(quantity, "Количество расхода должно быть положительным");
		if (normalized.compareTo(quantityRemaining) > 0) {
			throw new BusinessRuleException("Недостаточно остатка в партии");
		}
		this.quantityRemaining = this.quantityRemaining.subtract(normalized);
	}

	/**
	 * Writes off the whole batch if it is expired. Returns the negative quantity delta
	 * or empty when nothing was written off (idempotent for already empty/fresh batches).
	 */
	public Optional<BigDecimal> writeOffExpired(LocalDate today) {
		if (!isExpired(today) || quantityRemaining.signum() == 0) {
			return Optional.empty();
		}
		BigDecimal delta = quantityRemaining.negate();
		this.quantityRemaining = Quantity.ZERO;
		return Optional.of(delta);
	}

	/**
	 * Applies an inventory adjustment: sets remaining to the counted quantity and
	 * returns the delta (counted - previous remaining). No movement is created for zero.
	 */
	public BigDecimal adjustTo(BigDecimal countedQuantity) {
		BigDecimal counted = Quantity.requireNonNegative(countedQuantity, "Учтённое количество не может быть отрицательным");
		if (counted.compareTo(quantityReceived) > 0) {
			throw new BusinessRuleException("Учтённое количество не может превышать количество поступления");
		}
		BigDecimal delta = counted.subtract(quantityRemaining);
		this.quantityRemaining = counted;
		return delta;
	}

	public UUID getId() {
		return id;
	}

	public UUID getProductId() {
		return productId;
	}

	public UUID getPurchaseOrderLineId() {
		return purchaseOrderLineId;
	}

	public BigDecimal getQuantityReceived() {
		return quantityReceived;
	}

	public BigDecimal getQuantityRemaining() {
		return quantityRemaining;
	}

	public LocalDate getExpiryDate() {
		return expiryDate;
	}

	public Instant getReceivedAt() {
		return receivedAt;
	}

}
