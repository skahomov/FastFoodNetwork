package edu.ddd.cp.shared.analytics;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import edu.ddd.cp.config.ClickHouseProperties;
import jakarta.annotation.PreDestroy;

import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

/**
 * Dedicated JDBC access to ClickHouse. The pool is intentionally not exposed as a
 * Spring DataSource bean: the primary DataSource belongs to PostgreSQL/JPA.
 */
@Component
public class ClickHouseGateway implements AnalyticsFactSink {

	private static final String COMPLETED_ORDERS_SQL = """
			SELECT count() AS orders_count,
			       coalesce(sum(amount), toDecimal64(0, 2)) AS total_amount
			FROM completed_order_facts FINAL
			WHERE completed_at >= fromUnixTimestamp64Milli(?)
			  AND completed_at <  fromUnixTimestamp64Milli(?)
			""";

	private static final String INSERT_FACT_SQL = """
			INSERT INTO completed_order_facts
			    (order_id, completed_at, amount, currency, source_architecture, event_id)
			VALUES (CAST(? AS UUID), fromUnixTimestamp64Milli(?), ?, ?, ?, CAST(? AS UUID))
			""";

	private final HikariDataSource dataSource;
	private final ResourceLoader resourceLoader;
	private final String schemaLocation;
	private volatile boolean schemaReady;

	public ClickHouseGateway(ClickHouseProperties properties, ResourceLoader resourceLoader) {
		HikariConfig config = new HikariConfig();
		config.setJdbcUrl(properties.url());
		config.setUsername(properties.username());
		config.setPassword(properties.password());
		config.setMaximumPoolSize(properties.maximumPoolSize());
		config.setMinimumIdle(0);
		config.setConnectionTimeout(properties.connectionTimeoutMs());
		config.setValidationTimeout(Math.min(properties.connectionTimeoutMs(), 3000));
		config.setInitializationFailTimeout(-1);
		config.setPoolName("clickhouse-pool");
		this.dataSource = new HikariDataSource(config);
		this.resourceLoader = resourceLoader;
		this.schemaLocation = properties.schemaLocation();
	}

	/**
	 * Creates the analytics table if it does not exist yet. The method is idempotent and
	 * caches a successful initialization; a failed insert or an explicit call clears the
	 * flag so the next delivery attempt recreates the schema after ClickHouse recovers.
	 */
	public synchronized void ensureSchema() {
		if (schemaReady) {
			return;
		}
		Resource resource = resourceLoader.getResource(schemaLocation);
		String script;
		try {
			script = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
		}
		catch (IOException ex) {
			throw new ClickHouseUnavailableException("Не удалось прочитать DDL ClickHouse: " + schemaLocation, ex);
		}
		try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
			for (String sql : splitStatements(script)) {
				statement.execute(sql);
			}
			schemaReady = true;
		}
		catch (SQLException ex) {
			schemaReady = false;
			throw new ClickHouseUnavailableException("ClickHouse недоступен при инициализации схемы", ex);
		}
	}

	public CompletedOrdersReportData queryCompletedOrders(Instant fromUtc, Instant toUtcExclusive) {
		try (Connection connection = dataSource.getConnection();
				PreparedStatement statement = connection.prepareStatement(COMPLETED_ORDERS_SQL)) {
			statement.setLong(1, fromUtc.toEpochMilli());
			statement.setLong(2, toUtcExclusive.toEpochMilli());
			try (ResultSet resultSet = statement.executeQuery()) {
				if (!resultSet.next()) {
					return new CompletedOrdersReportData(0, BigDecimal.ZERO);
				}
				BigDecimal total = resultSet.getBigDecimal("total_amount");
				return new CompletedOrdersReportData(resultSet.getLong("orders_count"),
						total != null ? total : BigDecimal.ZERO);
			}
		}
		catch (SQLException ex) {
			throw new ClickHouseUnavailableException("Не удалось выполнить запрос к ClickHouse", ex);
		}
	}

	@Override
	public void insertCompletedOrderFact(OutboxEvent event) {
		ensureSchema();
		try (Connection connection = dataSource.getConnection();
				PreparedStatement statement = connection.prepareStatement(INSERT_FACT_SQL)) {
			statement.setString(1, event.orderId().toString());
			statement.setLong(2, event.completedAt().toEpochMilli());
			statement.setBigDecimal(3, event.amount());
			statement.setString(4, event.currency());
			statement.setString(5, event.sourceArchitecture());
			statement.setString(6, event.id().toString());
			statement.executeUpdate();
		}
		catch (SQLException ex) {
			// The table may have been dropped or ClickHouse may have restarted without it:
			// force schema initialization before the next delivery attempt.
			schemaReady = false;
			throw new ClickHouseUnavailableException("Не удалось сохранить факт заказа в ClickHouse", ex);
		}
	}

	/**
	 * Test helper that drops the analytical table to reproduce a ClickHouse instance that
	 * was unavailable during application startup.
	 */
	public void dropCompletedOrdersTable() {
		try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
			statement.execute("DROP TABLE IF EXISTS completed_order_facts");
			schemaReady = false;
		}
		catch (SQLException ex) {
			throw new ClickHouseUnavailableException("Не удалось удалить витрину ClickHouse", ex);
		}
	}

	/**
	 * Test helper that clears the analytical table between integration scenarios.
	 */
	public void clearCompletedOrders() {
		try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
			statement.execute("TRUNCATE TABLE completed_order_facts");
		}
		catch (SQLException ex) {
			throw new ClickHouseUnavailableException("Не удалось очистить витрину ClickHouse", ex);
		}
	}

	@PreDestroy
	public void close() {
		dataSource.close();
	}

	private static List<String> splitStatements(String script) {
		StringBuilder withoutComments = new StringBuilder();
		for (String line : script.split("\\R")) {
			String trimmed = line.stripLeading();
			if (trimmed.startsWith("--")) {
				continue;
			}
			withoutComments.append(line).append('\n');
		}
		List<String> statements = new ArrayList<>();
		for (String part : withoutComments.toString().split(";")) {
			String sql = part.strip();
			if (!sql.isEmpty()) {
				statements.add(sql);
			}
		}
		return statements;
	}

}
