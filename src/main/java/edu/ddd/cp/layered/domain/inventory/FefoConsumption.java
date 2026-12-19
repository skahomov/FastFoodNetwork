package edu.ddd.cp.layered.domain.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;

/**
 * FEFO allocation: first expired, first out. Eligible batches are those with a
 * positive remaining quantity and expiry date on or after the restaurant's today.
 * The total availability is checked before any batch is modified, so an insufficient
 * request never leaves partial changes.
 */
public final class FefoConsumption {

	private static final Comparator<StockBatch> FEFO_ORDER = Comparator
		.comparing(StockBatch::getExpiryDate)
		.thenComparing(StockBatch::getReceivedAt)
		.thenComparing(StockBatch::getId);

	private FefoConsumption() {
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
			.map(StockBatch::getQuantityRemaining)
			.reduce(Quantity.ZERO, BigDecimal::add);
		if (available.compareTo(required) < 0) {
			throw new BusinessRuleException("Недостаточно пригодного остатка: доступно " + available.stripTrailingZeros().toPlainString()
					+ ", требуется " + required.stripTrailingZeros().toPlainString());
		}

		List<Allocation> allocations = new ArrayList<>();
		BigDecimal left = required;
		for (StockBatch batch : eligible) {
			if (left.signum() == 0) {
				break;
			}
			BigDecimal take = left.min(batch.getQuantityRemaining());
			if (take.signum() > 0) {
				batch.consume(take);
				allocations.add(new Allocation(batch.getId(), batch.getProductId(), take));
				left = left.subtract(take);
			}
		}
		return allocations;
	}

}
