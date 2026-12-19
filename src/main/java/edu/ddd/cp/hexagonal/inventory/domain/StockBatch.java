package edu.ddd.cp.hexagonal.inventory.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;

/**
 * Stock batch aggregate. Expiry date is inclusive: the batch is usable on its expiry
 * day in the restaurant time zone and expired on the following day.
 */
public final class StockBatch {

	private final UUID id;

	private final UUID productId;

	private final UUID purchaseOrderLineId;

	private final BigDecimal quantityReceived;

	private BigDecimal quantityRemaining;

	private final LocalDate expiryDate;

	private final Instant receivedAt;

	private StockBatch(UUID id, UUID productId, UUID purchaseOrderLineId, BigDecimal quantityReceived,
			BigDecimal quantityRemaining, LocalDate expiryDate, Instant receivedAt) {
		if (id == null || productId == null) {
			throw new BusinessRuleException("Партия должна быть привязана к продукту");
		}
		if (expiryDate == null || receivedAt == null) {
			throw new BusinessRuleException("Для партии не заданы срок годности или дата поступления");
		}
		this.id = id;
		this.productId = productId;
		this.purchaseOrderLineId = purchaseOrderLineId;
		this.quantityReceived = quantityReceived;
		this.quantityRemaining = quantityRemaining;
		this.expiryDate = expiryDate;
		this.receivedAt = receivedAt;
	}

	public static StockBatch receive(UUID id, UUID productId, UUID purchaseOrderLineId, BigDecimal quantity,
			LocalDate expiryDate, Instant receivedAt) {
		BigDecimal normalized = Quantity.requirePositive(quantity, "Количество поступления должно быть положительным");
		return new StockBatch(id, productId, purchaseOrderLineId, normalized, normalized, expiryDate, receivedAt);
	}

	public static StockBatch restore(UUID id, UUID productId, UUID purchaseOrderLineId, BigDecimal quantityReceived,
			BigDecimal quantityRemaining, LocalDate expiryDate, Instant receivedAt) {
		BigDecimal received = Quantity.requirePositive(quantityReceived, "Количество поступления должно быть положительным");
		BigDecimal remaining = Quantity.requireNonNegative(quantityRemaining,
				"Остаток партии не может быть отрицательным");
		if (remaining.compareTo(received) > 0) {
			throw new BusinessRuleException("Остаток партии не может превышать количество поступления");
		}
		return new StockBatch(id, productId, purchaseOrderLineId, received, remaining, expiryDate, receivedAt);
	}

	public boolean isExpired(LocalDate today) {
		return expiryDate.isBefore(today);
	}

	public boolean isAvailable(LocalDate today) {
		return quantityRemaining.signum() > 0 && !isExpired(today);
	}

	public void consume(BigDecimal quantity) {
		BigDecimal normalized = Quantity.requirePositive(quantity, "Количество расхода должно быть положительным");
		if (normalized.compareTo(quantityRemaining) > 0) {
			throw new BusinessRuleException("Недостаточно остатка в партии");
		}
		this.quantityRemaining = this.quantityRemaining.subtract(normalized);
	}

	public Optional<BigDecimal> writeOffExpired(LocalDate today) {
		if (!isExpired(today) || quantityRemaining.signum() == 0) {
			return Optional.empty();
		}
		BigDecimal delta = quantityRemaining.negate();
		this.quantityRemaining = Quantity.ZERO;
		return Optional.of(delta);
	}

	public BigDecimal adjustTo(BigDecimal countedQuantity) {
		BigDecimal counted = Quantity.requireNonNegative(countedQuantity,
				"Учтённое количество не может быть отрицательным");
		if (counted.compareTo(quantityReceived) > 0) {
			throw new BusinessRuleException("Учтённое количество не может превышать количество поступления");
		}
		BigDecimal delta = counted.subtract(quantityRemaining);
		this.quantityRemaining = counted;
		return delta;
	}

	public UUID id() {
		return id;
	}

	public UUID productId() {
		return productId;
	}

	public UUID purchaseOrderLineId() {
		return purchaseOrderLineId;
	}

	public BigDecimal quantityReceived() {
		return quantityReceived;
	}

	public BigDecimal quantityRemaining() {
		return quantityRemaining;
	}

	public LocalDate expiryDate() {
		return expiryDate;
	}

	public Instant receivedAt() {
		return receivedAt;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof StockBatch batch && Objects.equals(id, batch.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}

}
