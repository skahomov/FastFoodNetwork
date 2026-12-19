package edu.ddd.cp.shared.demo;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Demo operational data for the "demo" profile. Reference data comes from Flyway V2;
 * this initializer adds opening stock batches (with receipt movements) and one open
 * low-stock alert. Tests never activate the demo profile.
 */
@Component
@Profile("demo")
public class DemoDataInitializer implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);

	private static final UUID BATCH_BUNS = UUID.fromString("44444444-4444-4444-4444-444444444401");
	private static final UUID BATCH_BEEF = UUID.fromString("44444444-4444-4444-4444-444444444402");
	private static final UUID BATCH_CHEESE = UUID.fromString("44444444-4444-4444-4444-444444444403");
	private static final UUID BATCH_POTATOES = UUID.fromString("44444444-4444-4444-4444-444444444404");
	private static final UUID BATCH_SYRUP = UUID.fromString("44444444-4444-4444-4444-444444444405");
	private static final UUID ALERT_POTATOES = UUID.fromString("55555555-5555-5555-5555-555555555501");

	private final JdbcClient jdbcClient;
	private final RestaurantCalendar calendar;

	public DemoDataInitializer(JdbcClient jdbcClient, RestaurantCalendar calendar) {
		this.jdbcClient = jdbcClient;
		this.calendar = calendar;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		Integer existingBatches = jdbcClient.sql("SELECT count(*) FROM stock_batches").query(Integer.class).single();
		if (existingBatches != null && existingBatches > 0) {
			log.info("Demo data already present: {} stock batches", existingBatches);
			return;
		}

		LocalDate today = calendar.today();
		UUID buns = insertBatch(BATCH_BUNS, "Булочка бриошь", new BigDecimal("140.000"), today.plusDays(5));
		insertBatch(BATCH_BEEF, "Котлета говяжья", new BigDecimal("18.000"), today.plusDays(3));
		insertBatch(BATCH_CHEESE, "Сыр чеддер", new BigDecimal("7.000"), today.plusDays(7));
		UUID potatoes = insertBatch(BATCH_POTATOES, "Картофель", new BigDecimal("12.000"), today.plusDays(10));
		insertBatch(BATCH_SYRUP, "Сироп для лимонада", new BigDecimal("8.000"), today.plusDays(30));

		// 12 kg of potatoes is below the critical level of 20 kg: one open alert for the manager.
		jdbcClient.sql("""
				INSERT INTO stock_alerts (id, product_id, status, opened_at)
				VALUES (:id, :productId, 'OPEN', :openedAt)
				ON CONFLICT DO NOTHING
				""")
			.param("id", ALERT_POTATOES)
			.param("productId", potatoes)
			.param("openedAt", OffsetDateTime.ofInstant(calendar.now(), ZoneOffset.UTC))
			.update();

		log.info("Demo data created: 5 stock batches and 1 open low-stock alert");
	}

	private UUID insertBatch(UUID batchId, String productName, BigDecimal quantity, LocalDate expiryDate) {
		UUID productId = jdbcClient.sql("SELECT id FROM products WHERE name = :name")
			.param("name", productName)
			.query(UUID.class)
			.single();
		UUID movementId = UUID.nameUUIDFromBytes(("demo-receipt:" + batchId).getBytes(StandardCharsets.UTF_8));
		OffsetDateTime now = OffsetDateTime.ofInstant(calendar.now(), ZoneOffset.UTC);

		jdbcClient.sql("""
				INSERT INTO stock_batches
				    (id, product_id, quantity_received, quantity_remaining, expiry_date, received_at)
				VALUES (:id, :productId, :quantity, :quantity, :expiryDate, :receivedAt)
				""")
			.param("id", batchId)
			.param("productId", productId)
			.param("quantity", quantity)
			.param("expiryDate", expiryDate)
			.param("receivedAt", now)
			.update();

		jdbcClient.sql("""
				INSERT INTO stock_movements
				    (id, batch_id, product_id, kind, quantity_delta, occurred_at)
				VALUES (:id, :batchId, :productId, 'RECEIPT', :quantity, :occurredAt)
				""")
			.param("id", movementId)
			.param("batchId", batchId)
			.param("productId", productId)
			.param("quantity", quantity)
			.param("occurredAt", now)
			.update();

		jdbcClient.sql("UPDATE products SET stock_version = stock_version + 1 WHERE id = :productId")
			.param("productId", productId)
			.update();
		return productId;
	}

}
