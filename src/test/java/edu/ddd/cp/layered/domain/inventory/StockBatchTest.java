package edu.ddd.cp.layered.domain.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockBatchTest {

	private static final UUID PRODUCT = UUID.fromString("22222222-2222-2222-2222-222222222201");

	private static final LocalDate TODAY = LocalDate.of(2026, 3, 10);

	private static final Instant RECEIVED = Instant.parse("2026-03-01T08:00:00Z");

	@Test
	void repeatedExpiryWriteOffIsIdempotent() {
		StockBatch expired = StockBatch.receive(UUID.randomUUID(), PRODUCT, null, new BigDecimal("4"),
				TODAY.minusDays(1), RECEIVED);

		Optional<BigDecimal> first = expired.writeOffExpired(TODAY);
		Optional<BigDecimal> second = expired.writeOffExpired(TODAY);

		assertThat(first).isPresent();
		assertThat(first.get()).isEqualByComparingTo("-4");
		assertThat(second).isEmpty();
		assertThat(expired.getQuantityRemaining()).isEqualByComparingTo("0");
	}

	@Test
	void expiryDayIsNotExpired() {
		StockBatch expiresToday = StockBatch.receive(UUID.randomUUID(), PRODUCT, null, new BigDecimal("4"), TODAY,
				RECEIVED);

		assertThat(expiresToday.isExpired(TODAY)).isFalse();
		assertThat(expiresToday.isAvailable(TODAY)).isTrue();
		assertThat(expiresToday.writeOffExpired(TODAY)).isEmpty();
		assertThat(expiresToday.getQuantityRemaining()).isEqualByComparingTo("4");
	}

	@Test
	void adjustmentReturnsDeltaAndRejectsQuantityAboveReceived() {
		StockBatch batch = StockBatch.receive(UUID.randomUUID(), PRODUCT, null, new BigDecimal("10"),
				TODAY.plusDays(5), RECEIVED);

		BigDecimal delta = batch.adjustTo(new BigDecimal("8"));

		assertThat(delta).isEqualByComparingTo("-2");
		assertThat(batch.getQuantityRemaining()).isEqualByComparingTo("8");
		assertThatThrownBy(() -> batch.adjustTo(new BigDecimal("11")))
			.isInstanceOf(BusinessRuleException.class);
		assertThat(batch.getQuantityRemaining()).isEqualByComparingTo("8");
		assertThatThrownBy(() -> batch.adjustTo(new BigDecimal("-1")))
			.isInstanceOf(BusinessRuleException.class);
	}

	@Test
	void receivingRequiresPositiveQuantity() {
		assertThatThrownBy(() -> StockBatch.receive(UUID.randomUUID(), PRODUCT, null, BigDecimal.ZERO,
				TODAY.plusDays(1), RECEIVED))
			.isInstanceOf(BusinessRuleException.class);
	}

}
