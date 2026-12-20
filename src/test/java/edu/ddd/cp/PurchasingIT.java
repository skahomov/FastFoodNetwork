package edu.ddd.cp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end Purchasing scenarios executed through both architecture prefixes against
 * the shared PostgreSQL schema.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PurchasingIT {

	private static final UUID SUPPLIER = UUID.fromString("11111111-1111-1111-1111-111111111102");

	private static final UUID BUNS = UUID.fromString("22222222-2222-2222-2222-222222222201");

	private static final UUID CHEESE = UUID.fromString("22222222-2222-2222-2222-222222222203");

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
	void fullSupplyCycleAcceptsOnlyAcceptedLinesAndRepeatedAcceptanceIsIdempotent(String prefix) throws Exception {
		mockMvc.perform(post(prefix + "/purchasing/orders").param("supplierId", SUPPLIER.toString()))
			.andExpect(status().is3xxRedirection())
			.andExpect(redirectedUrl(prefix + "/purchasing"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID orderId = onlyOrderId();
		assertThat(orderStatus(orderId)).isEqualTo("DRAFT");

		postAddLine(prefix, orderId, CHEESE, "5").andExpect(flash().attribute("successMessage", notNullValue()));
		postAddLine(prefix, orderId, BUNS, "20").andExpect(flash().attribute("successMessage", notNullValue()));
		UUID cheeseLine = lineId(orderId, CHEESE);
		UUID bunsLine = lineId(orderId, BUNS);
		assertThat(count("purchase_order_lines")).isEqualTo(2);

		mockMvc.perform(get(prefix + "/purchasing"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Молочная ферма")))
			.andExpect(content().string(containsString("Сыр чеддер")));

		mockMvc.perform(post(prefix + "/purchasing/orders/" + orderId + "/send"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(orderId)).isEqualTo("SENT");

		// Composition is frozen after sending.
		postAddLine(prefix, orderId, UUID.fromString("22222222-2222-2222-2222-222222222205"), "1")
			.andExpect(flash().attribute("errorMessage", containsString("черновике")));
		assertThat(count("purchase_order_lines")).isEqualTo(2);

		mockMvc.perform(post(prefix + "/purchasing/orders/" + orderId + "/confirm"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		mockMvc.perform(post(prefix + "/purchasing/orders/" + orderId + "/ship"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(orderId)).isEqualTo("SHIPPED");

		// Supplier rejection is forbidden after shipment.
		mockMvc.perform(post(prefix + "/purchasing/orders/" + orderId + "/reject"))
			.andExpect(flash().attribute("errorMessage", containsString("до отгрузки")));
		assertThat(orderStatus(orderId)).isEqualTo("SHIPPED");

		mockMvc.perform(post(prefix + "/purchasing/orders/" + orderId + "/arrive"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(orderId)).isEqualTo("ARRIVED");

		mockMvc.perform(get(prefix + "/purchasing"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Приёмка по позициям")));

		// Acceptance requires a decision for every line and an expiry for accepted lines.
		mockMvc
			.perform(post(prefix + "/purchasing/orders/" + orderId + "/accept").param("lineId",
					cheeseLine.toString())
				.param("decision", "ACCEPTED")
				.param("expiryDate", today.plusDays(5).toString()))
			.andExpect(flash().attribute("errorMessage", containsString("каждой строке")));
		mockMvc
			.perform(post(prefix + "/purchasing/orders/" + orderId + "/accept").param("lineId",
					cheeseLine.toString(), bunsLine.toString())
				.param("decision", "ACCEPTED", "REJECTED"))
			.andExpect(flash().attribute("errorMessage", containsString("срок годности")));
		assertThat(orderStatus(orderId)).isEqualTo("ARRIVED");

		String expiry = today.plusDays(5).toString();
		postAccept(prefix, orderId, cheeseLine, bunsLine, "ACCEPTED", "REJECTED", expiry, "", "",
				"  Повреждена упаковка ")
			.andExpect(flash().attribute("successMessage", notNullValue()));

		assertThat(orderStatus(orderId)).isEqualTo("ACCEPTED_WITH_RETURN");
		mockMvc.perform(get(prefix + "/purchasing"))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("Принят с возвратом")));
		assertThat(lineStatus(cheeseLine)).isEqualTo("ACCEPTED");
		assertThat(lineStatus(bunsLine)).isEqualTo("REJECTED");
		assertThat(scalar("SELECT rejection_reason FROM purchase_order_lines WHERE id = :id", bunsLine))
			.isEqualTo("Повреждена упаковка");
		assertThat(count("stock_batches")).isEqualTo(1);
		assertThat(count("stock_movements")).isEqualTo(1);
		Map<String, Object> batch = jdbcClient.sql("""
				SELECT product_id, purchase_order_line_id, quantity_received, quantity_remaining, expiry_date
				FROM stock_batches
				""").query().singleRow();
		assertThat(batch.get("product_id")).isEqualTo(CHEESE);
		assertThat(batch.get("purchase_order_line_id")).isEqualTo(cheeseLine);
		assertThat((BigDecimal) batch.get("quantity_received")).isEqualByComparingTo("5");
		assertThat((BigDecimal) batch.get("quantity_remaining")).isEqualByComparingTo("5");
		assertThat(batch.get("expiry_date").toString()).isEqualTo(expiry);

		// Repeating the same acceptance does not double stock or movements.
		postAccept(prefix, orderId, cheeseLine, bunsLine, "ACCEPTED", "REJECTED", expiry, "", "",
				"  Повреждена упаковка ")
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(count("stock_batches")).isEqualTo(1);
		assertThat(count("stock_movements")).isEqualTo(1);
		assertThat(orderStatus(orderId)).isEqualTo("ACCEPTED_WITH_RETURN");

		// Changing the expiry date of an already accepted line is rejected.
		postAccept(prefix, orderId, cheeseLine, bunsLine, "ACCEPTED", "REJECTED", today.plusDays(8).toString(), "",
				"", "  Повреждена упаковка ")
			.andExpect(flash().attribute("errorMessage", containsString("сроком годности")));
		assertThat(count("stock_batches")).isEqualTo(1);

		// Changing a decision of an inspected line is rejected.
		postAccept(prefix, orderId, cheeseLine, bunsLine, "ACCEPTED", "ACCEPTED", expiry, today.plusDays(6).toString(),
				"", "")
			.andExpect(flash().attribute("errorMessage", containsString("не может быть изменено")));
		assertThat(lineStatus(bunsLine)).isEqualTo("REJECTED");
		assertThat(count("stock_batches")).isEqualTo(1);
		assertThat(orderStatus(orderId)).isEqualTo("ACCEPTED_WITH_RETURN");
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void allRejectedOrderReturnsWithoutStockAndEmptyDraftCannotBeSent(String prefix) throws Exception {
		mockMvc.perform(post(prefix + "/purchasing/orders").param("supplierId", SUPPLIER.toString()))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID emptyOrderId = onlyOrderId();
		mockMvc.perform(post(prefix + "/purchasing/orders/" + emptyOrderId + "/send"))
			.andExpect(flash().attribute("errorMessage", containsString("пустой")));
		assertThat(orderStatus(emptyOrderId)).isEqualTo("DRAFT");

		postAddLine(prefix, emptyOrderId, BUNS, "10").andExpect(flash().attribute("successMessage", notNullValue()));
		UUID lineId = lineId(emptyOrderId, BUNS);
		mockMvc.perform(post(prefix + "/purchasing/orders/" + emptyOrderId + "/send"));
		mockMvc.perform(post(prefix + "/purchasing/orders/" + emptyOrderId + "/confirm"));
		mockMvc.perform(post(prefix + "/purchasing/orders/" + emptyOrderId + "/ship"));
		mockMvc.perform(post(prefix + "/purchasing/orders/" + emptyOrderId + "/arrive"));
		postAccept(prefix, emptyOrderId, lineId, null, "REJECTED", null, "", "", "Брак", null)
			.andExpect(flash().attribute("successMessage", notNullValue()));

		assertThat(orderStatus(emptyOrderId)).isEqualTo("RETURNED");
		assertThat(lineStatus(lineId)).isEqualTo("REJECTED");
		assertThat(count("stock_batches")).isZero();
		assertThat(count("stock_movements")).isZero();
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void managerPurchaseDecisionCreatesPrefilledDraftAndDeferDoesNot(String prefix) throws Exception {
		mockMvc.perform(post(prefix + "/inventory/receipts")
			.param("productId", CHEESE.toString())
			.param("quantity", "2")
			.param("expiryDate", today.plusDays(5).toString()))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID alertId = jdbcClient.sql("SELECT id FROM stock_alerts WHERE product_id = :id AND status = 'OPEN'")
			.param("id", CHEESE)
			.query(UUID.class)
			.single();
		assertThat(count("purchase_orders")).isZero();

		mockMvc
			.perform(post(prefix + "/inventory/alerts/" + alertId + "/decision").param("decision", "PURCHASE"))
			.andExpect(flash().attribute("successMessage", notNullValue()));

		assertThat(scalar("SELECT status FROM stock_alerts WHERE id = :id", alertId)).isEqualTo("DECIDED");
		assertThat(scalar("SELECT decision FROM stock_alerts WHERE id = :id", alertId)).isEqualTo("PURCHASE");
		assertThat(count("purchase_orders")).isEqualTo(1);
		UUID orderId = onlyOrderId();
		assertThat(orderStatus(orderId)).isEqualTo("DRAFT");
		Map<String, Object> line = jdbcClient.sql("""
				SELECT product_id, quantity, status FROM purchase_order_lines WHERE purchase_order_id = :id
				""").param("id", orderId).query().singleRow();
		assertThat(line.get("product_id")).isEqualTo(CHEESE);
		assertThat((BigDecimal) line.get("quantity")).isEqualByComparingTo("4");
		assertThat(line.get("status")).isEqualTo("NEW");
		assertThat(jdbcClient.sql("SELECT supplier_id FROM purchase_orders WHERE id = :id")
			.param("id", orderId)
			.query(UUID.class)
			.single()).isNotNull();

		// The draft is editable and can be sent as a usual purchase order.
		mockMvc.perform(post(prefix + "/purchasing/orders/" + orderId + "/send"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		assertThat(orderStatus(orderId)).isEqualTo("SENT");
	}

	@ParameterizedTest(name = "{0}")
	@ValueSource(strings = { "/layered", "/hexagonal" })
	void purchaseOrderCanBeContinuedInTheOtherArchitecture(String prefix) throws Exception {
		String other = prefix.equals("/layered") ? "/hexagonal" : "/layered";
		mockMvc.perform(post(prefix + "/purchasing/orders").param("supplierId", SUPPLIER.toString()))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		UUID orderId = onlyOrderId();
		postAddLine(prefix, orderId, CHEESE, "6").andExpect(flash().attribute("successMessage", notNullValue()));
		UUID lineId = lineId(orderId, CHEESE);
		mockMvc.perform(post(prefix + "/purchasing/orders/" + orderId + "/send"));
		mockMvc.perform(post(other + "/purchasing/orders/" + orderId + "/confirm"))
			.andExpect(flash().attribute("successMessage", notNullValue()));
		mockMvc.perform(post(other + "/purchasing/orders/" + orderId + "/ship"));
		mockMvc.perform(post(other + "/purchasing/orders/" + orderId + "/arrive"));
		postAccept(other, orderId, lineId, null, "ACCEPTED", null, today.plusDays(7).toString(), "", "", null)
			.andExpect(flash().attribute("successMessage", notNullValue()));

		assertThat(orderStatus(orderId)).isEqualTo("ACCEPTED");
		assertThat(count("stock_batches")).isEqualTo(1);
		assertThat(jdbcClient.sql("SELECT product_id FROM stock_batches").query(UUID.class).single())
			.isEqualTo(CHEESE);
	}

	private org.springframework.test.web.servlet.ResultActions postAddLine(String prefix, UUID orderId, UUID productId,
			String quantity) throws Exception {
		return mockMvc
			.perform(post(prefix + "/purchasing/orders/" + orderId + "/lines").param("productId", productId.toString())
				.param("quantity", quantity));
	}

	private org.springframework.test.web.servlet.ResultActions postAccept(String prefix, UUID orderId, UUID line1,
			UUID line2, String decision1, String decision2, String expiry1, String expiry2, String reason1,
			String reason2) throws Exception {
		var request = post(prefix + "/purchasing/orders/" + orderId + "/accept")
			.param("lineId", line1.toString())
			.param("decision", decision1)
			.param("expiryDate", expiry1 == null ? "" : expiry1)
			.param("rejectionReason", reason1 == null ? "" : reason1);
		if (line2 != null) {
			request.param("lineId", line2.toString())
				.param("decision", decision2)
				.param("expiryDate", expiry2 == null ? "" : expiry2)
				.param("rejectionReason", reason2 == null ? "" : reason2);
		}
		return mockMvc.perform(request);
	}

	private UUID onlyOrderId() {
		List<UUID> ids = jdbcClient.sql("SELECT id FROM purchase_orders").query(UUID.class).list();
		assertThat(ids).hasSize(1);
		return ids.get(0);
	}

	private UUID lineId(UUID orderId, UUID productId) {
		return jdbcClient.sql("""
				SELECT id FROM purchase_order_lines WHERE purchase_order_id = :orderId AND product_id = :productId
				""").param("orderId", orderId).param("productId", productId).query(UUID.class).single();
	}

	private String orderStatus(UUID orderId) {
		return scalar("SELECT status FROM purchase_orders WHERE id = :id", orderId);
	}

	private String lineStatus(UUID lineId) {
		return scalar("SELECT status FROM purchase_order_lines WHERE id = :id", lineId);
	}

	private String scalar(String sql, UUID id) {
		return jdbcClient.sql(sql).param("id", id).query(String.class).single();
	}

	private int count(String table) {
		Integer value = jdbcClient.sql("SELECT count(*) FROM " + table).query(Integer.class).single();
		return value != null ? value : 0;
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

}
