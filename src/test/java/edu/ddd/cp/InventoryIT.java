package edu.ddd.cp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import edu.ddd.cp.shared.ui.ArchitectureSection;
import edu.ddd.cp.shared.ui.inventory.InventoryPageView;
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
 * End-to-end Inventory scenarios executed through both architecture prefixes against
 * the shared PostgreSQL schema. Every test starts from an empty stock state and keeps
 * reference products from Flyway V2.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class InventoryIT {

	private static final UUID BUNS = UUID.fromString("22222222-2222-2222-2222-222222222201");

	private static final UUID CHEESE = UUID.fromString("22222222-2222-2222-2222-222222222203");

	private static final UUID SYRUP = UUID.fromString("22222222-2222-2222-2222-222222222205");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcClient jdbcClient;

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
	void receiptCreatesBatchMovementVersionAndIsIdempotentByPurchaseOrderLine(String prefix) throws Exception {
		UUID lineId = UUID.randomUUID();
		UUID orderId = UUID.randomUUID();
		UUID supplierId = UUID.fromString("11111111-1111-1111-1111-111111111101");
		jdbcClient.sql("INSERT INTO purchase_orders (id, supplier_id, status) VALUES (:id, :supplierId, 'DRAFT')")
			.param("id", orderId)
			.param("supplierId", supplierId)
			.update();
		jdbcClient.sql("""
				INSERT INTO purchase_order_lines (id, purchase_order_id, product_id, quantity)
				VALUES (:id, :orderId, :productId, 20)
				""").param("id", lineId).param("orderId", orderId).param("productId", BUNS).update();

		postReceipt(prefix, BUNS, "20", today.plusDays(5), lineId)
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl(prefix + "/inventory"))
			.andExpect(flash().attribute("successMessage", notNullValue()));

		// Repeated processing of the same purchase order line must not double the stock.
		postReceipt(prefix, BUNS, "20", today.plusDays(5), lineId)
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", notNullValue()));

		assertThat(count("stock_batches")).isEqualTo(1);
		assertThat(count("stock_movements")).isEqualTo(1);
		assertThat(movementCount("RECEIPT", BUNS)).isEqualTo(1);
		assertThat(stockVersion(BUNS)).isEqualTo(1);
		assertThat(scalarDecimal("SELECT quantity_remaining FROM stock_batches")).isEqualByComparingTo("20");
		assertThat(scalarDecimal("SELECT quantity_delta FROM stock_movements")).isEqualByComparingTo("20");
		assertThat(alertCount(BUNS, "OPEN")).isEqualTo(1);

		// Replenishment above the critical level (50 pcs) closes the open alert.
		postReceipt(prefix, BUNS, "40", today.plusDays(6), null)
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", notNullValue()));

		assertThat(count("stock_batches")).isEqualTo(2);
		assertThat(stockVersion(BUNS)).isEqualTo(2);
		assertThat(alertCount(BUNS, "OPEN")).isZero();
		assertThat(alertCount(BUNS, "CLOSED")).isEqualTo(1);
		assertThat(jdbcClient.sql("SELECT closed_at FROM stock_alerts WHERE product_id = :id")
			.param("id", BUNS)
			.query(java.time.Instant.class)
			.single()).isNotNull();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void fefoConsumptionUsesEarliestExpiryAndRejectsOverConsumptionWithoutPartialChanges(String prefix)
			throws Exception {
		postReceipt(prefix, SYRUP, "3", today.plusDays(2), null).andExpect(status().is3xxRedirection());
		postReceipt(prefix, SYRUP, "4", today.plusDays(5), null).andExpect(status().is3xxRedirection());

		List<Map<String, Object>> batches = jdbcClient.sql("""
				SELECT id, expiry_date, quantity_remaining
				FROM stock_batches WHERE product_id = :productId
				ORDER BY expiry_date
				""").param("productId", SYRUP).query().listOfRows();
		UUID firstBatch = (UUID) batches.get(0).get("id");
		UUID secondBatch = (UUID) batches.get(1).get("id");

		mockMvc
			.perform(post(prefix + "/inventory/consumption").param("productId", SYRUP.toString())
				.param("quantity", "5"))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl(prefix + "/inventory"))
			.andExpect(flash().attribute("successMessage", notNullValue()));

		assertThat(batchRemaining(firstBatch)).isEqualByComparingTo("0");
		assertThat(batchRemaining(secondBatch)).isEqualByComparingTo("2");
		assertThat(stockVersion(SYRUP)).isEqualTo(3);
		assertThat(movementCount("CONSUMPTION", SYRUP)).isEqualTo(2);
		// 2 l left is at or below the critical level of 5 l: the closed alert was reopened.
		assertThat(alertCount(SYRUP, "OPEN")).isEqualTo(1);

		// Over-consumption must fail without partial changes.
		mockMvc
			.perform(post(prefix + "/inventory/consumption").param("productId", SYRUP.toString())
				.param("quantity", "3"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("errorMessage", containsString("Недостаточно")));

		assertThat(batchRemaining(firstBatch)).isEqualByComparingTo("0");
		assertThat(batchRemaining(secondBatch)).isEqualByComparingTo("2");
		assertThat(stockVersion(SYRUP)).isEqualTo(3);
		assertThat(movementCount("CONSUMPTION", SYRUP)).isEqualTo(2);
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void expiredBatchIsExcludedFromConsumptionAndWriteOffIsIdempotent(String prefix) throws Exception {
		postReceipt(prefix, SYRUP, "1", today, null).andExpect(status().is3xxRedirection());
		postReceipt(prefix, SYRUP, "5", today.minusDays(1), null).andExpect(status().is3xxRedirection());

		List<Map<String, Object>> batches = jdbcClient.sql("""
				SELECT id, expiry_date FROM stock_batches
				WHERE product_id = :productId ORDER BY expiry_date
				""").param("productId", SYRUP).query().listOfRows();
		UUID expiredBatch = (UUID) batches.get(0).get("id");
		UUID todayBatch = (UUID) batches.get(1).get("id");

		// Expiry day itself is inclusive: 1 l expiring today can be consumed.
		mockMvc
			.perform(post(prefix + "/inventory/consumption").param("productId", SYRUP.toString())
				.param("quantity", "1"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", notNullValue()));

		assertThat(batchRemaining(todayBatch)).isEqualByComparingTo("0");
		assertThat(batchRemaining(expiredBatch)).isEqualByComparingTo("5");
		assertThat(movementCount("CONSUMPTION", SYRUP)).isEqualTo(1);

		// Nothing usable is left: the expired batch cannot be consumed.
		mockMvc
			.perform(post(prefix + "/inventory/consumption").param("productId", SYRUP.toString())
				.param("quantity", "1"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("errorMessage", containsString("Недостаточно")));
		assertThat(batchRemaining(expiredBatch)).isEqualByComparingTo("5");

		mockMvc.perform(post(prefix + "/inventory/expiry-writeoff"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", containsString("1")));

		assertThat(batchRemaining(expiredBatch)).isEqualByComparingTo("0");
		assertThat(movementCount("EXPIRY_WRITEOFF", SYRUP)).isEqualTo(1);
		assertThat(jdbcClient.sql("""
				SELECT quantity_delta FROM stock_movements
				WHERE product_id = :id AND kind = 'EXPIRY_WRITEOFF'
				""").param("id", SYRUP).query(BigDecimal.class).single()).isEqualByComparingTo("-5");
		int versionAfterWriteOff = stockVersion(SYRUP);

		// Repeated write-off creates no new movements and does not bump stock version.
		mockMvc.perform(post(prefix + "/inventory/expiry-writeoff"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", containsString("нет")));

		assertThat(movementCount("EXPIRY_WRITEOFF", SYRUP)).isEqualTo(1);
		assertThat(stockVersion(SYRUP)).isEqualTo(versionAfterWriteOff);
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void inventoryCountAppliesAdjustmentAndRejectsStaleCount(String prefix) throws Exception {
		postReceipt(prefix, CHEESE, "10", today.plusDays(10), null).andExpect(status().is3xxRedirection());
		UUID batchId = jdbcClient.sql("SELECT id FROM stock_batches").query(UUID.class).single();
		assertThat(stockVersion(CHEESE)).isEqualTo(1);

		mockMvc.perform(post(prefix + "/inventory/counts"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID firstCountId = openCountId();
		assertThat(scalarDecimal("SELECT snapshot_qty FROM inventory_count_lines WHERE count_id = :id",
				firstCountId))
			.isEqualByComparingTo("10");
		assertThat(jdbcClient.sql("SELECT stock_version FROM inventory_count_lines WHERE count_id = :id")
			.param("id", firstCountId)
			.query(Integer.class)
			.single()).isEqualTo(1);

		mockMvc
			.perform(post(prefix + "/inventory/counts/" + firstCountId + "/apply").param("batchId",
					batchId.toString())
				.param("countedQty", "8"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", notNullValue()));

		assertThat(batchRemaining(batchId)).isEqualByComparingTo("8");
		assertThat(stockVersion(CHEESE)).isEqualTo(2);
		assertThat(scalar("SELECT status FROM inventory_counts WHERE id = :id", firstCountId)).isEqualTo("APPLIED");
		assertThat(jdbcClient.sql("SELECT completed_at FROM inventory_counts WHERE id = :id")
			.param("id", firstCountId)
			.query(java.time.Instant.class)
			.single()).isNotNull();
		assertThat(jdbcClient.sql("""
				SELECT quantity_delta FROM stock_movements
				WHERE kind = 'INVENTORY_ADJUSTMENT' AND cause_id = :id
				""").param("id", firstCountId).query(BigDecimal.class).single()).isEqualByComparingTo("-2");

		// Reapplying an already applied count is rejected.
		mockMvc
			.perform(post(prefix + "/inventory/counts/" + firstCountId + "/apply").param("batchId",
					batchId.toString())
				.param("countedQty", "7"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("errorMessage", containsString("уже завершена")));
		assertThat(batchRemaining(batchId)).isEqualByComparingTo("8");

		// Second count: stock changes after the snapshot, so applying is rejected and STALE is persisted.
		mockMvc.perform(post(prefix + "/inventory/counts"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID staleCountId = openCountId();

		mockMvc
			.perform(post(prefix + "/inventory/consumption").param("productId", CHEESE.toString())
				.param("quantity", "1"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(batchRemaining(batchId)).isEqualByComparingTo("7");
		assertThat(stockVersion(CHEESE)).isEqualTo(3);

		mockMvc
			.perform(post(prefix + "/inventory/counts/" + staleCountId + "/apply").param("batchId",
					batchId.toString())
				.param("countedQty", "7"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("errorMessage", containsString("изменился")));

		assertThat(scalar("SELECT status FROM inventory_counts WHERE id = :id", staleCountId)).isEqualTo("STALE");
		assertThat(jdbcClient.sql("SELECT completed_at FROM inventory_counts WHERE id = :id")
			.param("id", staleCountId)
			.query(java.time.Instant.class)
			.single()).isNotNull();
		assertThat(batchRemaining(batchId)).isEqualByComparingTo("7");
		assertThat(stockVersion(CHEESE)).isEqualTo(3);
		assertThat(jdbcClient.sql("""
				SELECT count(*) FROM stock_movements
				WHERE kind = 'INVENTORY_ADJUSTMENT' AND cause_id = :id
				""").param("id", staleCountId).query(Integer.class).single()).isZero();
		assertThat(scalarDecimal("SELECT counted_qty FROM inventory_count_lines WHERE count_id = :id",
				staleCountId))
			.isEqualByComparingTo("8");
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void lowStockAlertIsOpenedOnceDecidedByManagerAndClosedAfterReplenishment(String prefix) throws Exception {
		postReceipt(prefix, CHEESE, "2", today.plusDays(5), null).andExpect(status().is3xxRedirection());
		UUID alertId = jdbcClient.sql("SELECT id FROM stock_alerts WHERE product_id = :id AND status = 'OPEN'")
			.param("id", CHEESE)
			.query(UUID.class)
			.single();

		// Another receipt still below the critical level (4 kg) does not open a second alert.
		postReceipt(prefix, CHEESE, "1", today.plusDays(6), null).andExpect(status().is3xxRedirection());
		assertThat(alertCount(CHEESE, "OPEN")).isEqualTo(1);
		assertThat(alertTotal(CHEESE)).isEqualTo(1);

		// DEFER requires a comment.
		mockMvc
			.perform(post(prefix + "/inventory/alerts/" + alertId + "/decision").param("decision", "DEFER")
				.param("comment", "   "))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("errorMessage", containsString("комментарий")));
		assertThat(scalar("SELECT status FROM stock_alerts WHERE id = :id", alertId)).isEqualTo("OPEN");

		mockMvc
			.perform(post(prefix + "/inventory/alerts/" + alertId + "/decision").param("decision", "DEFER")
				.param("comment", " Заказать у поставщика в понедельник "))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", notNullValue()));

		Map<String, Object> decided = jdbcClient.sql("""
				SELECT status, decision, decision_comment FROM stock_alerts WHERE id = :id
				""").param("id", alertId).query().singleRow();
		assertThat(decided.get("status")).isEqualTo("DECIDED");
		assertThat(decided.get("decision")).isEqualTo("DEFER");
		assertThat(decided.get("decision_comment")).isEqualTo("Заказать у поставщика в понедельник");

		// Decision cannot be changed after it is saved.
		mockMvc
			.perform(post(prefix + "/inventory/alerts/" + alertId + "/decision").param("decision", "PURCHASE"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("errorMessage", containsString("открытому")));
		assertThat(scalar("SELECT decision FROM stock_alerts WHERE id = :id", alertId)).isEqualTo("DEFER");

		// Replenishment above critical level closes the alert but preserves the decision.
		postReceipt(prefix, CHEESE, "5", today.plusDays(7), null).andExpect(status().is3xxRedirection());
		Map<String, Object> closed = jdbcClient.sql("""
				SELECT status, closed_at, decision, decision_comment FROM stock_alerts WHERE id = :id
				""").param("id", alertId).query().singleRow();
		assertThat(closed.get("status")).isEqualTo("CLOSED");
		assertThat(closed.get("closed_at")).isNotNull();
		assertThat(closed.get("decision")).isEqualTo("DEFER");
		assertThat(closed.get("decision_comment")).isEqualTo("Заказать у поставщика в понедельник");
		assertThat(alertCount(CHEESE, "OPEN")).isZero();

		// Consumption below the critical level opens a new alert after closing.
		mockMvc
			.perform(post(prefix + "/inventory/consumption").param("productId", CHEESE.toString())
				.param("quantity", "8"))
			.andExpect(status().is3xxRedirection())
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(alertTotal(CHEESE)).isEqualTo(2);
		assertThat(alertCount(CHEESE, "OPEN")).isEqualTo(1);
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void inventoryPageExposesSharedViewModel(String prefix) throws Exception {
		postReceipt(prefix, CHEESE, "3", today.plusDays(5), null).andExpect(status().is3xxRedirection());
		Architecture architecture = Architecture.fromPath(prefix).orElseThrow();

		mockMvc.perform(get(prefix + "/inventory"))
			.andExpect(status().isOk())
			.andExpect(model().attribute("arch", architecture))
			.andExpect(model().attribute("section", ArchitectureSection.INVENTORY))
			.andExpect(model().attribute("inventory", instanceOf(InventoryPageView.class)))
			.andExpect(model().attribute("products", notNullValue()))
			.andExpect(model().attribute("batches", notNullValue()))
			.andExpect(model().attribute("movements", notNullValue()))
			.andExpect(model().attribute("counts", notNullValue()))
			.andExpect(model().attribute("alerts", notNullValue()));

		InventoryPageView view = (InventoryPageView) mockMvc.perform(get(prefix + "/inventory"))
			.andReturn()
			.getModelAndView()
			.getModel()
			.get("inventory");
		assertThat(view.batches()).hasSize(1);
		assertThat(view.batches().get(0).productName()).isNotBlank();
		assertThat(view.alerts()).hasSize(1);
		assertThat(view.alerts().get(0).status()).isEqualTo("OPEN");
		assertThat(view.products()).hasSize(5);
	}

	private org.springframework.test.web.servlet.ResultActions postReceipt(String prefix, UUID productId,
			String quantity, LocalDate expiryDate, UUID purchaseOrderLineId) throws Exception {
		var request = post(prefix + "/inventory/receipts").param("productId", productId.toString())
			.param("quantity", quantity)
			.param("expiryDate", expiryDate.toString());
		if (purchaseOrderLineId != null) {
			request.param("purchaseOrderLineId", purchaseOrderLineId.toString());
		}
		return mockMvc.perform(request);
	}

	private void cleanup() {
		jdbcClient.sql("DELETE FROM stock_movements").update();
		jdbcClient.sql("DELETE FROM inventory_count_lines").update();
		jdbcClient.sql("DELETE FROM inventory_counts").update();
		jdbcClient.sql("DELETE FROM stock_batches").update();
		jdbcClient.sql("DELETE FROM stock_alerts").update();
		jdbcClient.sql("DELETE FROM purchase_order_lines").update();
		jdbcClient.sql("DELETE FROM purchase_orders").update();
		jdbcClient.sql("UPDATE products SET stock_version = 0").update();
	}

	private int count(String table) {
		Integer value = jdbcClient.sql("SELECT count(*) FROM " + table).query(Integer.class).single();
		return value != null ? value : 0;
	}

	private int movementCount(String kind, UUID productId) {
		Integer value = jdbcClient.sql("""
				SELECT count(*) FROM stock_movements WHERE kind = :kind AND product_id = :productId
				""").param("kind", kind).param("productId", productId).query(Integer.class).single();
		return value != null ? value : 0;
	}

	private int alertCount(UUID productId, String status) {
		Integer value = jdbcClient.sql("""
				SELECT count(*) FROM stock_alerts WHERE product_id = :productId AND status = :status
				""").param("productId", productId).param("status", status).query(Integer.class).single();
		return value != null ? value : 0;
	}

	private int alertTotal(UUID productId) {
		Integer value = jdbcClient.sql("SELECT count(*) FROM stock_alerts WHERE product_id = :productId")
			.param("productId", productId)
			.query(Integer.class)
			.single();
		return value != null ? value : 0;
	}

	private int stockVersion(UUID productId) {
		return jdbcClient.sql("SELECT stock_version FROM products WHERE id = :id")
			.param("id", productId)
			.query(Integer.class)
			.single();
	}

	private BigDecimal batchRemaining(UUID batchId) {
		return jdbcClient.sql("SELECT quantity_remaining FROM stock_batches WHERE id = :id")
			.param("id", batchId)
			.query(BigDecimal.class)
			.single();
	}

	private BigDecimal scalarDecimal(String sql) {
		return jdbcClient.sql(sql).query(BigDecimal.class).single();
	}

	private BigDecimal scalarDecimal(String sql, UUID id) {
		return jdbcClient.sql(sql).param("id", id).query(BigDecimal.class).single();
	}

	private String scalar(String sql, UUID id) {
		return jdbcClient.sql(sql).param("id", id).query(String.class).single();
	}

	private UUID openCountId() {
		return jdbcClient.sql("SELECT id FROM inventory_counts WHERE status = 'IN_PROGRESS'")
			.query(UUID.class)
			.single();
	}

}
