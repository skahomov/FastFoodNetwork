package edu.ddd.cp.shared.ui;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import edu.ddd.cp.config.RestaurantProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UiFormatTest {

	private final UiFormat format = new UiFormat(new RestaurantProperties("FastFood Network", "Europe/Moscow", "RUB"));

	@Test
	void formatsInstantInRestaurantTimezoneAcrossDayBoundary() {
		assertThat(format.dateTime(Instant.parse("2026-12-19T23:30:00Z"))).isEqualTo("20/12/26 02:30");
		assertThat(format.dateTime(Instant.parse("2026-12-19T16:36:02.382142Z"))).isEqualTo("19/12/26 19:36");
		assertThat(format.dateTime(null)).isEqualTo("—");
	}

	@Test
	void formatsDatesAndQuantitiesWithTwoFractionDigits() {
		assertThat(format.date(LocalDate.of(2026, 12, 20))).isEqualTo("20/12/26");
		assertThat(format.qty(new BigDecimal("10.00"))).isEqualTo("10,00");
		assertThat(format.qty(new BigDecimal("1234.5"))).isEqualTo("1\u00A0234,50");
		assertThat(format.money(new BigDecimal("1250.00"), "RUB")).isEqualTo("1\u00A0250,00\u00A0₽");
		assertThat(format.inputQty(new BigDecimal("10.00"))).isEqualTo("10.00");
	}

	@Test
	void translatesUnitsAndInternalStatuses() {
		assertThat(format.unit("pcs")).isEqualTo("шт.");
		assertThat(format.unit("kg")).isEqualTo("кг");
		assertThat(format.unit("l")).isEqualTo("л");
		assertThat(format.movementKind("CONSUMPTION")).isEqualTo("Списание");
		assertThat(format.countStatus("IN_PROGRESS")).isEqualTo("Идёт подсчёт");
		assertThat(format.purchaseStatus("ACCEPTED_WITH_RETURN")).isEqualTo("Принят с возвратом");
	}

}
