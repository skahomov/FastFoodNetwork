package edu.ddd.cp.hexagonal.inventory.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;

/**
 * Pure domain service for FEFO consumption. Order: expiry date, receipt instant, id.
 * Only non-expired batches with positive remaining quantity participate. Total
 * availability is validated before any batch is mutated.
 */
public final class FefoAllocator {

	private static final Comparator<StockBatch> FEFO_ORDER = Comparator.comparing(StockBatch::expiryDate)
		.thenComparing(StockBatch::receivedAt)
		.thenComparing(StockBatch::id);

	private FefoAllocator() {
	}

	public record Allocation(UUID batchId, UUID productId, BigDecimal quantity) {
	}

	public static List<Allocation> consume(List<StockBatch> batches, BigDecimal quantity, LocalDate today) {
		BigDecimal required = Quantity.requirePositive(quantity, "Количество расхода должно быть положительным");
		List<StockBatch> eligible = batches.stream()
			.filter(batch -> batch.isAvailable(today))
			.sorted(FEFO_ORDER)
			.toList();
		BigDecimal available = eligible.stream()
			.map(StockBatch::quantityRemaining)
			.reduce(Quantity.ZERO, BigDecimal::add);
		if (available.compareTo(required) < 0) {
			throw new BusinessRuleException("Недостаточно пригодного остатка: доступно "
					+ available.stripTrailingZeros().toPlainString() + ", требуется "
					+ required.stripTrailingZeros().toPlainString());
		}

		List<Allocation> allocations = new ArrayList<>();
		BigDecimal left = required;
		for (StockBatch batch : eligible) {
			if (left.signum() == 0) {
				break;
			}
			BigDecimal take = left.min(batch.quantityRemaining());
			if (take.signum() > 0) {
				batch.consume(take);
				allocations.add(new Allocation(batch.id(), batch.productId(), take));
				left = left.subtract(take);
			}
		}
		return allocations;
	}

}
