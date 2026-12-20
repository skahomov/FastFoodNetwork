package edu.ddd.cp;

import edu.ddd.cp.shared.analytics.ClickHouseGateway;
import edu.ddd.cp.shared.analytics.CompletedOrdersReportData;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class ApplicationIT {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	@Autowired
	private ClickHouseGateway clickHouseGateway;

	@Test
	void flywayMigrationsCreateSchemaAndReferenceData() {
		assertThat(count("products")).isEqualTo(5);
		assertThat(count("suppliers")).isEqualTo(3);
		assertThat(count("menu_items")).isEqualTo(4);
		assertThat(count("stock_batches")).isZero();
		assertThat(count("analytics_outbox")).isZero();
	}

	@Test
	void landingPageOffersWorkingSectionsAndReport() throws Exception {
		mockMvc.perform(get("/"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Склад")))
			.andExpect(content().string(containsString("Закупки")))
			.andExpect(content().string(containsString("Заказы")))
			.andExpect(content().string(containsString("Кухня")))
			.andExpect(content().string(containsString("/report/completed-orders")))
			.andExpect(content().string(not(containsString("M0–M4"))));
	}

	@Test
	void layeredAndHexagonalRootsOpenInventory() throws Exception {
		mockMvc.perform(get("/layered"))
			.andExpect(status().is3xxRedirection())
			.andExpect(content().string(""));

		mockMvc.perform(get("/hexagonal"))
			.andExpect(status().is3xxRedirection());
	}

	@Test
	void workingPagesDoNotExposeArchitectureOrMilestones() throws Exception {
		mockMvc.perform(get("/layered/inventory"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Остатки продуктов")))
			.andExpect(content().string(not(containsString("Layered Architecture"))))
			.andExpect(content().string(not(containsString("M0–M4"))));

		mockMvc.perform(get("/hexagonal/orders"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Список заказов")))
			.andExpect(content().string(not(containsString("Гексагональная"))));
	}

	@Test
	void unknownSectionReturnsNotFound() throws Exception {
		mockMvc.perform(get("/layered/unknown"))
			.andExpect(status().isNotFound());
	}

	@Test
	void clickHouseSchemaIsInitializedAndSharedReportIsAvailable() throws Exception {
		CompletedOrdersReportData data = clickHouseGateway.queryCompletedOrders(
				java.time.Instant.parse("2026-01-01T00:00:00Z"),
				java.time.Instant.parse("2026-02-01T00:00:00Z"));
		assertThat(data.ordersCount()).isZero();
		assertThat(data.totalAmount()).isEqualByComparingTo("0.00");

		mockMvc.perform(get("/report/completed-orders"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Выданные заказы")))
			.andExpect(content().string(containsString("Состояние данных")))
			.andExpect(content().string(not(containsString("Отчёт временно недоступен"))));
	}

	@Test
	void invalidReportPeriodIsRejectedWithMessage() throws Exception {
		mockMvc.perform(get("/report/completed-orders")
				.param("from", "2026-02-01")
				.param("to", "2026-01-01"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("не может быть позже")));
	}

	private int count(String table) {
		Integer value = jdbcClient.sql("SELECT count(*) FROM " + table).query(Integer.class).single();
		return value != null ? value : 0;
	}

}
