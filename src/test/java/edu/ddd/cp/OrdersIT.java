package edu.ddd.cp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.shared.analytics.ClickHouseGateway;
import edu.ddd.cp.shared.analytics.CompletedOrdersReport;
import edu.ddd.cp.shared.analytics.CompletedOrdersReportService;
import edu.ddd.cp.shared.analytics.OutboxRelay;
import edu.ddd.cp.shared.analytics.RelayResult;
import edu.ddd.cp.shared.ui.orders.OrdersPageView;
import edu.ddd.cp.shared.web.Architecture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end Orders, kitchen board, outbox relay and ClickHouse report scenarios for
 * both architecture prefixes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class OrdersIT {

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

	private LocalDate today;

	@BeforeEach
	void setUp() {
		cleanup();
		today = LocalDate.now(ZoneId.of("Europe/Moscow"));
	}

	@AfterEach
	void tearDown() {
		cleanup();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void fullOrderLifecycleKitchenBoardCancellationAndAnalytics(String prefix) throws Exception {
		// Draft order and composition changes.
		mockMvc.perform(post(prefix + "/orders"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl(prefix + "/orders"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID orderId = onlyOrderId();
		assertThat(orderStatus(orderId)).isEqualTo("DRAFT");

		mockMvc
			.perform(post(prefix + "/orders/" + orderId + "/lines").param("menuItemId", BURGER.toString())
				.param("quantity", "1"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		mockMvc
			.perform(post(prefix + "/orders/" + orderId + "/lines").param("menuItemId", FRIES.toString())
				.param("quantity", "2"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID burgerLine = lineId(orderId, BURGER);
		UUID friesLine = lineId(orderId, FRIES);
		assertThat(orderTotal(orderId)).isEqualByComparingTo("647.00");

		// Duplicate menu item is rejected; quantity changes recalculate line and order totals.
		mockMvc
			.perform(post(prefix + "/orders/" + orderId + "/lines").param("menuItemId", BURGER.toString())
				.param("quantity", "1"))
			.andExpect(flash().attribute("errorMessage", containsString("уже добавлена")));
		mockMvc
			.perform(post(prefix + "/orders/" + orderId + "/lines/" + burgerLine + "/quantity").param("quantity", "2"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderTotal(orderId)).isEqualByComparingTo("996.00");
		assertThat(lineTotal(burgerLine)).isEqualByComparingTo("698.00");

		// Transfer to kitchen is forbidden for an empty draft.
		mockMvc.perform(post(prefix + "/orders"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID emptyOrderId = otherOrderId(orderId);
		mockMvc.perform(post(prefix + "/orders/" + emptyOrderId + "/place"))
			.andExpect(flash().attribute("errorMessage", containsString("пустой")));
		assertThat(orderStatus(emptyOrderId)).isEqualTo("DRAFT");
		mockMvc.perform(post(prefix + "/orders/" + emptyOrderId + "/cancel"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(emptyOrderId)).isEqualTo("CANCELLED");

		// Cancellation is still allowed in PLACED.
		mockMvc.perform(post(prefix + "/orders"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID placedCancelledId = thirdOrderId(orderId, emptyOrderId);
		mockMvc
			.perform(post(prefix + "/orders/" + placedCancelledId + "/lines").param("menuItemId", FRIES.toString())
				.param("quantity", "1"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		mockMvc.perform(post(prefix + "/orders/" + placedCancelledId + "/place"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		mockMvc.perform(post(prefix + "/orders/" + placedCancelledId + "/cancel"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(placedCancelledId)).isEqualTo("CANCELLED");

		// Placing freezes the composition and snapshots.
		mockMvc.perform(post(prefix + "/orders/" + orderId + "/place"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(orderId)).isEqualTo("PLACED");
		mockMvc
			.perform(post(prefix + "/orders/" + orderId + "/lines").param("menuItemId",
					UUID.fromString("33333333-3333-3333-3333-333333333303").toString())
				.param("quantity", "1"))
			.andExpect(flash().attribute("errorMessage", containsString("черновике")));
		mockMvc
			.perform(post(prefix + "/orders/" + orderId + "/lines/" + burgerLine + "/quantity").param("quantity", "1"))
			.andExpect(flash().attribute("errorMessage", containsString("черновике")));
		assertThat(orderStatus(orderId)).isEqualTo("PLACED");

		// Kitchen board: start preparation, per-line readiness, cancellation now forbidden.
		mockMvc.perform(post(prefix + "/kitchen/" + orderId + "/start"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl(prefix + "/kitchen"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(orderId)).isEqualTo("IN_PREPARATION");
		mockMvc.perform(post(prefix + "/kitchen/" + orderId + "/cancel"))
			.andExpect(flash().attribute("errorMessage", containsString("до начала приготовления")));
		assertThat(orderStatus(orderId)).isEqualTo("IN_PREPARATION");
		mockMvc.perform(post(prefix + "/kitchen/" + orderId + "/complete"))
			.andExpect(flash().attribute("errorMessage", containsString("готовый")));

		mockMvc.perform(post(prefix + "/kitchen/" + orderId + "/lines/" + burgerLine + "/ready"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(orderId)).isEqualTo("IN_PREPARATION");
		mockMvc.perform(post(prefix + "/kitchen/" + orderId + "/lines/" + friesLine + "/ready"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(orderId)).isEqualTo("READY");
		assertThat(jdbcClient.sql("SELECT ready_at FROM customer_orders WHERE id = :id")
			.param("id", orderId)
			.query(Instant.class)
			.single()).isNotNull();

		// Completion writes completed_at and one outbox event atomically; repeat is idempotent.
		mockMvc.perform(post(prefix + "/orders/" + orderId + "/complete"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(orderId)).isEqualTo("COMPLETED");
		Instant completedAt = jdbcClient.sql("SELECT completed_at FROM customer_orders WHERE id = :id")
			.param("id", orderId)
			.query(Instant.class)
			.single();
		assertThat(completedAt).isNotNull();
		assertThat(outboxCount(orderId)).isEqualTo(1);

		mockMvc.perform(post(prefix + "/orders/" + orderId + "/complete"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(outboxCount(orderId)).isEqualTo(1);
		assertThat(jdbcClient.sql("SELECT completed_at FROM customer_orders WHERE id = :id")
			.param("id", orderId)
			.query(Instant.class)
			.single()).isEqualTo(completedAt);

		Map<String, Object> event = jdbcClient.sql("""
				SELECT event_type, payload_json->>'sourceArchitecture' AS arch,
				       payload_json->>'amount' AS amount, processed_at
				FROM analytics_outbox WHERE aggregate_id = :id
				""").param("id", orderId).query().singleRow();
		assertThat(event.get("event_type")).isEqualTo("CustomerOrderCompleted");
		assertThat(event.get("arch")).isEqualTo(Architecture.fromPath(prefix).orElseThrow().slug());
		assertThat(new BigDecimal((String) event.get("amount"))).isEqualByComparingTo("996.00");
		assertThat(event.get("processed_at")).isNull();
		// Cancelled orders never reach the outbox.
		assertThat(outboxCount(emptyOrderId)).isZero();
		assertThat(outboxCount(placedCancelledId)).isZero();

		// Manual relay delivers the event; repeated relay does not change report metrics.
		RelayResult firstRun = outboxRelay.relayPending();
		assertThat(firstRun.processed()).isEqualTo(1);
		assertThat(firstRun.failed()).isZero();
		assertThat(outboxProcessedAt(orderId)).isNotNull();

		CompletedOrdersReport report = reportService.load(today, today);
		assertThat(report.available()).isTrue();
		assertThat(report.ordersCount()).isEqualTo(1);
		assertThat(report.totalAmount()).isEqualByComparingTo("996.00");
		assertThat(report.pendingEvents()).isZero();

		RelayResult secondRun = outboxRelay.relayPending();
		assertThat(secondRun.processed()).isZero();
		assertThat(reportService.load(today, today).ordersCount()).isEqualTo(1);
		assertThat(reportService.load(today, today).totalAmount()).isEqualByComparingTo("996.00");

		// Report period boundaries follow restaurant dates: tomorrow has no facts.
		CompletedOrdersReport tomorrow = reportService.load(today.plusDays(1), today.plusDays(1));
		assertThat(tomorrow.ordersCount()).isZero();
		assertThat(tomorrow.totalAmount()).isEqualByComparingTo("0.00");
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void ordersAndKitchenPagesExposeSharedViewModel(String prefix) throws Exception {
		mockMvc.perform(post(prefix + "/orders"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID orderId = onlyOrderId();
		mockMvc
			.perform(post(prefix + "/orders/" + orderId + "/lines").param("menuItemId", BURGER.toString())
				.param("quantity", "2"))
			.andExpect(flash().attribute("successMessage", notNullValue()));

		mockMvc.perform(get(prefix + "/orders"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("arch", Architecture.fromPath(prefix).orElseThrow()))
			.andExpect(model().attribute("orders", instanceOf(OrdersPageView.class)))
			.andExpect(model().attribute("menuItems", notNullValue()))
			.andExpect(model().attribute("orderRows", notNullValue()));
		mockMvc.perform(get(prefix + "/kitchen"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("kitchen", instanceOf(OrdersPageView.class)))
			.andExpect(model().attribute("orders", instanceOf(OrdersPageView.class)));

		OrdersPageView view = (OrdersPageView) mockMvc.perform(get(prefix + "/orders"))
			.andReturn()
			.getModelAndView()
			.getModel()
			.get("orders");
		assertThat(view.menuItems()).hasSize(4);
		assertThat(view.orders()).hasSize(1);
		assertThat(view.orders().get(0).totalAmount()).isEqualByComparingTo("698.00");
		assertThat(view.orders().get(0).lines()).hasSize(1);
		assertThat(view.orders().get(0).lines().get(0).nameSnapshot()).isEqualTo("Чизбургер");
	}

	private UUID onlyOrderId() {
		List<UUID> ids = jdbcClient.sql("SELECT id FROM customer_orders").query(UUID.class).list();
		assertThat(ids).hasSize(1);
		return ids.get(0);
	}

	private UUID otherOrderId(UUID first) {
		return jdbcClient.sql("SELECT id FROM customer_orders WHERE id <> :id").param("id", first)
			.query(UUID.class)
			.single();
	}

	private UUID thirdOrderId(UUID first, UUID second) {
		return jdbcClient.sql("SELECT id FROM customer_orders WHERE id NOT IN (:a, :b)")
			.param("a", first)
			.param("b", second)
			.query(UUID.class)
			.single();
	}

	private UUID lineId(UUID orderId, UUID menuItemId) {
		return jdbcClient.sql("""
				SELECT id FROM customer_order_lines
				WHERE order_id = :orderId AND menu_item_id = :menuItemId
				""").param("orderId", orderId).param("menuItemId", menuItemId).query(UUID.class).single();
	}

	private String orderStatus(UUID orderId) {
		return jdbcClient.sql("SELECT status FROM customer_orders WHERE id = :id")
			.param("id", orderId)
			.query(String.class)
			.single();
	}

	private BigDecimal orderTotal(UUID orderId) {
		return jdbcClient.sql("SELECT total_amount FROM customer_orders WHERE id = :id")
			.param("id", orderId)
			.query(BigDecimal.class)
			.single();
	}

	private BigDecimal lineTotal(UUID lineId) {
		return jdbcClient.sql("SELECT line_total FROM customer_order_lines WHERE id = :id")
			.param("id", lineId)
			.query(BigDecimal.class)
			.single();
	}

	private int outboxCount(UUID aggregateId) {
		Integer value = jdbcClient.sql("SELECT count(*) FROM analytics_outbox WHERE aggregate_id = :id")
			.param("id", aggregateId)
			.query(Integer.class)
			.single();
		return value != null ? value : 0;
	}

	private Instant outboxProcessedAt(UUID aggregateId) {
		return jdbcClient.sql("SELECT processed_at FROM analytics_outbox WHERE aggregate_id = :id")
			.param("id", aggregateId)
			.query(Instant.class)
			.single();
	}

	private void cleanup() {
		jdbcClient.sql("DELETE FROM analytics_outbox").update();
		jdbcClient.sql("DELETE FROM customer_order_lines").update();
		jdbcClient.sql("DELETE FROM customer_orders").update();
		clickHouseGateway.clearCompletedOrders();
	}

}
