package edu.ddd.cp.layered.domain.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InventoryCountTest {

	private static final Instant NOW = Instant.parse("2026-03-10T09:00:00Z");

	@Test
	void countTransitionsOnceAndRejectsSecondApplication() {
		InventoryCount count = InventoryCount.start(UUID.randomUUID(), NOW,
				List.of(InventoryCountLine.snapshot(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("5"), 1)));

		count.markApplied(NOW.plusSeconds(60));

		assertThat(count.getStatus()).isEqualTo(InventoryCountStatus.APPLIED);
		assertThat(count.getCompletedAt()).isEqualTo(NOW.plusSeconds(60));
		assertThatThrownBy(() -> count.markApplied(NOW.plusSeconds(120)))
			.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(count::ensureInProgress).isInstanceOf(BusinessRuleException.class);
	}

	@Test
	void countCanBeMarkedStale() {
		InventoryCount count = InventoryCount.start(UUID.randomUUID(), NOW,
				List.of(InventoryCountLine.snapshot(UUID.randomUUID(), UUID.randomUUID(), new BigDecimal("5"), 1)));

		count.markStale(NOW.plusSeconds(30));

		assertThat(count.getStatus()).isEqualTo(InventoryCountStatus.STALE);
		assertThat(count.getCompletedAt()).isEqualTo(NOW.plusSeconds(30));
	}

	@Test
	void countRequiresAtLeastOneDistinctBatch() {
		UUID batchId = UUID.randomUUID();
		assertThatThrownBy(() -> InventoryCount.start(UUID.randomUUID(), NOW, List.of()))
			.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> InventoryCount.start(UUID.randomUUID(), NOW,
				List.of(InventoryCountLine.snapshot(UUID.randomUUID(), batchId, new BigDecimal("1"), 1),
						InventoryCountLine.snapshot(UUID.randomUUID(), batchId, new BigDecimal("2"), 1))))
			.isInstanceOf(BusinessRuleException.class);
	}

	@Test
	void staleAdjustmentIsRejectedWhenProductStockVersionChanged() {
		Product product = new Product(UUID.randomUUID(), "Картофель", "kg", new BigDecimal("20"), 2);
		product.registerStockChange();

		assertThat(product.getStockVersion()).isEqualTo(3);
		product.ensureVersion(3);
		assertThatThrownBy(() -> product.ensureVersion(2)).isInstanceOf(StaleInventoryCountException.class);
	}

	@Test
	void countedQuantityChangeUpdatesDelta() {
		InventoryCountLine line = InventoryCountLine.snapshot(UUID.randomUUID(), UUID.randomUUID(),
				new BigDecimal("10"), 1);

		line.changeCountedTo(new BigDecimal("8"));

		assertThat(line.getCountedQty()).isEqualByComparingTo("8");
		assertThat(line.adjustmentDelta()).isEqualByComparingTo("-2");
		assertThatThrownBy(() -> line.changeCountedTo(new BigDecimal("-1")))
			.isInstanceOf(BusinessRuleException.class);
	}

}
