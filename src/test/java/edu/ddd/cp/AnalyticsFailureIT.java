package edu.ddd.cp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import edu.ddd.cp.shared.analytics.AnalyticsFactSink;
import edu.ddd.cp.shared.analytics.ClickHouseGateway;
import edu.ddd.cp.shared.analytics.ClickHouseUnavailableException;
import edu.ddd.cp.shared.analytics.CompletedOrdersReport;
import edu.ddd.cp.shared.analytics.CompletedOrdersReportService;
import edu.ddd.cp.shared.analytics.OutboxEvent;
import edu.ddd.cp.shared.analytics.OutboxRelay;
import edu.ddd.cp.shared.analytics.RelayResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Failure, backoff, manual retry and replay-deduplication scenarios for the outbox
 * relay. ClickHouse availability is controlled by a test sink that delegates to the
 * real ClickHouse gateway when healthy.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, AnalyticsFailureIT.ControllableSinkConfig.class })
class AnalyticsFailureIT {

	private static final UUID BURGER = UUID.fromString("33333333-3333-3333-3333-333333333301");

	private static final UUID FRIES = UUID.fromString("33333333-3333-3333-3333-333333333302");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

	@Autowired
	private OutboxRelay outboxRelay;

	@Autowired
	private ClickHouseGateway clickHouseGateway;

	@Autowired
	private CompletedOrdersReportService reportService;

	@Autowired
	private ControllableFactSink sink;

	private LocalDate today;

	@BeforeEach
	void setUp() {
		cleanup();
		sink.failing = false;
		today = LocalDate.now(ZoneId.of("Europe/Moscow"));
	}

	@AfterEach
	void tearDown() {
		sink.failing = false;
		cleanup();
	}

	@Test
	void failedDeliveryStaysPendingThenRecoversAndReplayDoesNotDoubleReport() throws Exception {
		UUID firstOrder = createAndCompleteOrder("/layered", BURGER, 2);
		Instant beforeFailure = Instant.now();
		sink.failing = true;

		RelayResult failedRun = outboxRelay.relayPending();
		assertThat(failedRun.processed()).isZero();
		assertThat(failedRun.failed()).isEqualTo(1);

		var pending = jdbcClient.sql("""
				SELECT processed_at, attempts, last_error, next_attempt_at
				FROM analytics_outbox WHERE aggregate_id = :id
				""").param("id", firstOrder).query().singleRow();
		assertThat(pending.get("processed_at")).isNull();
		assertThat(pending.get("attempts")).isEqualTo(1);
		assertThat((String) pending.get("last_error")).contains("Simulated ClickHouse outage");
		Object nextAttemptRaw = pending.get("next_attempt_at");
		Instant nextAttemptAt = nextAttemptRaw instanceof java.sql.Timestamp timestamp ? timestamp.toInstant()
				: (Instant) nextAttemptRaw;
		assertThat(nextAttemptAt).isAfter(beforeFailure.plusMillis(500));

		// Backoff prevents an immediate repeated attempt.
		RelayResult blockedRun = outboxRelay.relayPending();
		assertThat(blockedRun.processed()).isZero();
		assertThat(blockedRun.failed()).isZero();
		assertThat(jdbcClient.sql("SELECT attempts FROM analytics_outbox WHERE aggregate_id = :id")
			.param("id", firstOrder)
			.query(Integer.class)
			.single()).isEqualTo(1);
		CompletedOrdersReport unavailableReport = reportService.load(today, today);
		assertThat(unavailableReport.ordersCount()).isZero();
		assertThat(unavailableReport.pendingEvents()).isEqualTo(1);

		// ClickHouse recovered: the manual action retries immediately despite backoff.
		sink.failing = false;
		RelayResult recoveryRun = outboxRelay.retryNow();
		assertThat(recoveryRun.processed()).isEqualTo(1);
		assertThat(recoveryRun.failed()).isZero();
		var delivered = jdbcClient.sql("""
				SELECT processed_at, attempts, last_error FROM analytics_outbox WHERE aggregate_id = :id
				""").param("id", firstOrder).query().singleRow();
		assertThat(delivered.get("processed_at")).isNotNull();
		assertThat(delivered.get("last_error")).isNull();
		assertThat(delivered.get("attempts")).isEqualTo(1);

		CompletedOrdersReport report = reportService.load(today, today);
		assertThat(report.ordersCount()).isEqualTo(1);
		assertThat(report.totalAmount()).isEqualByComparingTo("698.00");
		assertThat(report.pendingEvents()).isZero();

		// A second order from the other architecture proves architecture switching shares analytics.
		UUID secondOrder = createAndCompleteOrder("/hexagonal", FRIES, 1);
		assertThat(outboxRelay.relayPending().processed()).isEqualTo(1);
		CompletedOrdersReport twoOrders = reportService.load(today, today);
		assertThat(twoOrders.ordersCount()).isEqualTo(2);
		assertThat(twoOrders.totalAmount()).isEqualByComparingTo("847.00");

		// Simulate a crash after the ClickHouse insert but before the PostgreSQL acknowledgement:
		// the same event is replayed and ReplacingMergeTree FINAL keeps the metrics unchanged.
		jdbcClient.sql("UPDATE analytics_outbox SET processed_at = NULL WHERE aggregate_id = :id")
			.param("id", secondOrder)
			.update();
		RelayResult replayRun = outboxRelay.relayPending();
		assertThat(replayRun.processed()).isEqualTo(1);
		assertThat(replayRun.failed()).isZero();
		CompletedOrdersReport afterReplay = reportService.load(today, today);
		assertThat(afterReplay.ordersCount()).isEqualTo(2);
		assertThat(afterReplay.totalAmount()).isEqualByComparingTo("847.00");
		assertThat(afterReplay.pendingEvents()).isZero();
	}

	@Test
	void missingClickHouseSchemaIsRecreatedOnDeliveryWithoutRestart() throws Exception {
		// Simulates a startup with ClickHouse unavailable: the table was never created.
		clickHouseGateway.dropCompletedOrdersTable();
		UUID orderId = createAndCompleteOrder("/layered", BURGER, 1);

		RelayResult run = outboxRelay.relayPending();

		assertThat(run.processed()).isEqualTo(1);
		assertThat(run.failed()).isZero();
		CompletedOrdersReport report = reportService.load(today, today);
		assertThat(report.ordersCount()).isEqualTo(1);
		assertThat(report.totalAmount()).isEqualByComparingTo("349.00");
		assertThat(report.pendingEvents()).isZero();
	}

	@Test
	void retryButtonEndpointAttemptsDeliveryAndReportsResult() throws Exception {
		createAndCompleteOrder("/layered", BURGER, 1);
		sink.failing = true;

		mockMvc.perform(post("/report/completed-orders/retry"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/report/completed-orders"))
			.andExpect(flash().attribute("errorMessage", containsString("Не все данные удалось обновить")));
		assertThat(jdbcClient.sql("SELECT processed_at FROM analytics_outbox")
			.query(Instant.class)
			.optional()).isEmpty();

		sink.failing = false;
		mockMvc.perform(post("/report/completed-orders/retry"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl("/report/completed-orders"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(jdbcClient.sql("SELECT processed_at FROM analytics_outbox")
			.query(Instant.class)
			.single()).isNotNull();
		assertThat(reportService.load(today, today).ordersCount()).isEqualTo(1);
	}

	private UUID createAndCompleteOrder(String prefix, UUID menuItemId, int quantity) throws Exception {
		mockMvc.perform(post(prefix + "/orders"))
			.andExpect(status().is3xxRedirection());
		UUID orderId = jdbcClient.sql("SELECT id FROM customer_orders ORDER BY created_at DESC, id DESC LIMIT 1")
			.query(UUID.class)
			.single();
		mockMvc
			.perform(post(prefix + "/orders/" + orderId + "/lines").param("menuItemId", menuItemId.toString())
				.param("quantity", String.valueOf(quantity)))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID lineId = jdbcClient.sql("SELECT id FROM customer_order_lines WHERE order_id = :id")
			.param("id", orderId)
			.query(UUID.class)
			.single();
		mockMvc.perform(post(prefix + "/orders/" + orderId + "/place"));
		mockMvc.perform(post(prefix + "/kitchen/" + orderId + "/start"));
		mockMvc.perform(post(prefix + "/kitchen/" + orderId + "/lines/" + lineId + "/ready"));
		mockMvc.perform(post(prefix + "/orders/" + orderId + "/complete"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		return orderId;
	}

	private void cleanup() {
		jdbcClient.sql("DELETE FROM analytics_outbox").update();
		jdbcClient.sql("DELETE FROM customer_order_lines").update();
		jdbcClient.sql("DELETE FROM customer_orders").update();
		clickHouseGateway.ensureSchema();
		clickHouseGateway.clearCompletedOrders();
	}

	@TestConfiguration(proxyBeanMethods = false)
	static class ControllableSinkConfig {

		@Bean
		@Primary
		ControllableFactSink controllableFactSink(ClickHouseGateway gateway) {
			return new ControllableFactSink(gateway);
		}

	}

	static class ControllableFactSink implements AnalyticsFactSink {

		private final ClickHouseGateway delegate;

		private volatile boolean failing;

		ControllableFactSink(ClickHouseGateway delegate) {
			this.delegate = delegate;
		}

		@Override
		public void insertCompletedOrderFact(OutboxEvent event) {
			if (failing) {
				throw new ClickHouseUnavailableException("Simulated ClickHouse outage", null);
			}
			delegate.insertCompletedOrderFact(event);
		}

	}

}
