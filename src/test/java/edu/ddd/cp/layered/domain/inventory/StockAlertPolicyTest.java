package edu.ddd.cp.layered.domain.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockAlertPolicyTest {

	private static final Instant NOW = Instant.parse("2026-03-10T09:00:00Z");

	private final Product product = new Product(UUID.randomUUID(), "Картофель", "kg", new BigDecimal("20"), 1);

	@Test
	void alertIsOpenedOnceAndClosedAfterReplenishment() {
		List<StockAlert> alerts = new ArrayList<>();

		List<StockAlert> opened = StockAlertPolicy.evaluate(product, new BigDecimal("20"), alerts, NOW);
		assertThat(opened).hasSize(1);
		StockAlert alert = opened.get(0);
		assertThat(alert.getStatus()).isEqualTo(AlertStatus.OPEN);
		alerts.add(alert);

		List<StockAlert> again = StockAlertPolicy.evaluate(product, new BigDecimal("12"), alerts, NOW.plusSeconds(5));
		assertThat(again).isEmpty();
		assertThat(alerts).hasSize(1);

		alert.decide(AlertDecision.DEFER, "  ждём поставку в пятницу  ");
		assertThat(alert.getStatus()).isEqualTo(AlertStatus.DECIDED);
		assertThat(alert.getDecision()).isEqualTo(AlertDecision.DEFER);
		assertThat(alert.getDecisionComment()).isEqualTo("ждём поставку в пятницу");

		Instant replenishedAt = NOW.plusSeconds(60);
		List<StockAlert> closed = StockAlertPolicy.evaluate(product, new BigDecimal("20.001"), alerts,
				replenishedAt);
		assertThat(closed).containsExactly(alert);
		assertThat(alert.getStatus()).isEqualTo(AlertStatus.CLOSED);
		assertThat(alert.getClosedAt()).isEqualTo(replenishedAt);
		assertThat(alert.getDecision()).isEqualTo(AlertDecision.DEFER);
		assertThat(alert.getDecisionComment()).isEqualTo("ждём поставку в пятницу");

		assertThat(StockAlertPolicy.evaluate(product, new BigDecimal("30"), alerts, NOW.plusSeconds(120))).isEmpty();
	}

	@Test
	void newOpenAlertIsCreatedWhenOnlyDecidedAlertExists() {
		StockAlert decided = StockAlert.open(UUID.randomUUID(), product.getId(), NOW);
		decided.decide(AlertDecision.PURCHASE, null);

		List<StockAlert> changed = StockAlertPolicy.evaluate(product, new BigDecimal("5"), List.of(decided),
				NOW.plusSeconds(10));

		assertThat(changed).hasSize(1);
		assertThat(changed.get(0).getStatus()).isEqualTo(AlertStatus.OPEN);
		assertThat(changed.get(0).getId()).isNotEqualTo(decided.getId());
	}

	@Test
	void decisionRulesAreEnforced() {
		StockAlert alert = StockAlert.open(UUID.randomUUID(), product.getId(), NOW);

		assertThatThrownBy(() -> alert.decide(AlertDecision.DEFER, "   "))
			.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> alert.decide(null, null)).isInstanceOf(BusinessRuleException.class);
		assertThat(alert.getStatus()).isEqualTo(AlertStatus.OPEN);

		alert.decide(AlertDecision.PURCHASE, null);
		assertThat(alert.getStatus()).isEqualTo(AlertStatus.DECIDED);
		assertThat(alert.getDecision()).isEqualTo(AlertDecision.PURCHASE);
		assertThat(alert.getDecisionComment()).isNull();
		assertThatThrownBy(() -> alert.decide(AlertDecision.DEFER, "позже"))
			.isInstanceOf(BusinessRuleException.class);
	}

}
