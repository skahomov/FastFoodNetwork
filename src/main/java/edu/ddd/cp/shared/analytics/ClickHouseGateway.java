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
public class ClickHouseGateway {

	private static final String COMPLETED_ORDERS_SQL = """
			SELECT count() AS orders_count,
			       coalesce(sum(amount), toDecimal64(0, 2)) AS total_amount
			FROM completed_order_facts FINAL
			WHERE completed_at >= fromUnixTimestamp64Milli(?)
			  AND completed_at <  fromUnixTimestamp64Milli(?)
			""";

	private final HikariDataSource dataSource;
	private final ResourceLoader resourceLoader;
	private final String schemaLocation;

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

	public void ensureSchema() {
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
		}
		catch (SQLException ex) {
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
