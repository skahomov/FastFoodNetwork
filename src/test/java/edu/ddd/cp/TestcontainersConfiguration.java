package edu.ddd.cp;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.clickhouse.ClickHouseContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

	public static final String POSTGRES_IMAGE = "postgres:17-alpine";
	public static final String CLICKHOUSE_IMAGE = "clickhouse/clickhouse-server:25.8.33-alpine";

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		return new PostgreSQLContainer(DockerImageName.parse(POSTGRES_IMAGE));
	}

	@Bean
	ClickHouseContainer clickHouseContainer() {
		return new ClickHouseContainer(DockerImageName.parse(CLICKHOUSE_IMAGE))
			.withUsername("fastfood")
			.withPassword("fastfood")
			.withDatabaseName("fastfood");
	}

	@Bean
	DynamicPropertyRegistrar clickHouseProperties(ClickHouseContainer clickHouseContainer) {
		return registry -> {
			registry.add("app.clickhouse.url", clickHouseContainer::getJdbcUrl);
			registry.add("app.clickhouse.username", clickHouseContainer::getUsername);
			registry.add("app.clickhouse.password", clickHouseContainer::getPassword);
			registry.add("app.clickhouse.schema-initialization-enabled", () -> "true");
		};
	}

}
