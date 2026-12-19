package edu.ddd.cp.layered.domain.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FefoConsumptionTest {

	private static final UUID PRODUCT = UUID.fromString("22222222-2222-2222-2222-222222222205");

	private static final LocalDate TODAY = LocalDate.of(2026, 3, 10);

	@Test
	void consumesEarliestExpiringBatchesFirstAndLeavesRemainderInSecondBatch() {
		StockBatch first = batch("00000000-0000-0000-0000-000000000001", "3.000", TODAY.plusDays(2),
				Instant.parse("2026-03-01T08:00:00Z"));
		StockBatch second = batch("00000000-0000-0000-0000-000000000002", "4.000", TODAY.plusDays(5),
				Instant.parse("2026-03-02T08:00:00Z"));

		List<FefoConsumption.Allocation> allocations = FefoConsumption.consume(List.of(second, first),
				new BigDecimal("5"), TODAY);

		assertThat(first.getQuantityRemaining()).isEqualByComparingTo("0");
		assertThat(second.getQuantityRemaining()).isEqualByComparingTo("2");
		assertThat(allocations).extracting(FefoConsumption.Allocation::batchId, FefoConsumption.Allocation::quantity)
			.containsExactly(
					org.assertj.core.groups.Tuple.tuple(first.getId(), new BigDecimal("3.000")),
					org.assertj.core.groups.Tuple.tuple(second.getId(), new BigDecimal("2.000")));
	}

	@Test
	void usesReceiptInstantAndIdAsTieBreakersForEqualExpiryDates() {
		StockBatch laterReceipt = batch("00000000-0000-0000-0000-000000000003", "2.000", TODAY.plusDays(3),
				Instant.parse("2026-03-02T08:00:00Z"));
		StockBatch earlierReceipt = batch("00000000-0000-0000-0000-000000000004", "2.000", TODAY.plusDays(3),
				Instant.parse("2026-03-01T08:00:00Z"));

		FefoConsumption.consume(List.of(laterReceipt, earlierReceipt), new BigDecimal("1"), TODAY);

		assertThat(earlierReceipt.getQuantityRemaining()).isEqualByComparingTo("1");
		assertThat(laterReceipt.getQuantityRemaining()).isEqualByComparingTo("2");
	}

	@Test
	void insufficientQuantityDoesNotChangeAnyBatch() {
		StockBatch first = batch("00000000-0000-0000-0000-000000000001", "3.000", TODAY.plusDays(2),
				Instant.parse("2026-03-01T08:00:00Z"));
		StockBatch second = batch("00000000-0000-0000-0000-000000000002", "4.000", TODAY.plusDays(5),
				Instant.parse("2026-03-02T08:00:00Z"));

		assertThatThrownBy(() -> FefoConsumption.consume(List.of(first, second), new BigDecimal("8"), TODAY))
			.isInstanceOf(BusinessRuleException.class);

		assertThat(first.getQuantityRemaining()).isEqualByComparingTo("3");
		assertThat(second.getQuantityRemaining()).isEqualByComparingTo("4");
	}

	@Test
	void expiredBatchIsExcludedAndExpiryDayItselfIsStillUsable() {
		StockBatch expiresToday = batch("00000000-0000-0000-0000-000000000001", "5.000", TODAY,
				Instant.parse("2026-03-01T08:00:00Z"));
		StockBatch expiredYesterday = batch("00000000-0000-0000-0000-000000000002", "5.000", TODAY.minusDays(1),
				Instant.parse("2026-02-01T08:00:00Z"));

		FefoConsumption.consume(List.of(expiresToday, expiredYesterday), new BigDecimal("5"), TODAY);

		assertThat(expiresToday.getQuantityRemaining()).isEqualByComparingTo("0");
		assertThat(expiredYesterday.getQuantityRemaining()).isEqualByComparingTo("5");

		assertThatThrownBy(() -> FefoConsumption.consume(List.of(expiresToday, expiredYesterday),
				new BigDecimal("0.001"), TODAY))
			.isInstanceOf(BusinessRuleException.class);
		assertThat(expiredYesterday.getQuantityRemaining()).isEqualByComparingTo("5");
	}

	@Test
	void rejectsNonPositiveQuantity() {
		StockBatch batch = batch("00000000-0000-0000-0000-000000000001", "3.000", TODAY.plusDays(2),
				Instant.parse("2026-03-01T08:00:00Z"));

		assertThatThrownBy(() -> FefoConsumption.consume(List.of(batch), BigDecimal.ZERO, TODAY))
			.isInstanceOf(BusinessRuleException.class);
		assertThat(batch.getQuantityRemaining()).isEqualByComparingTo("3");
	}

	private StockBatch batch(String id, String quantity, LocalDate expiryDate, Instant receivedAt) {
		return StockBatch.receive(UUID.fromString(id), PRODUCT, null, new BigDecimal(quantity), expiryDate, receivedAt);
	}

}
