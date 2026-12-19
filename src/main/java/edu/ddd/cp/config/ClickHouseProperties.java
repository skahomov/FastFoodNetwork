package edu.ddd.cp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.clickhouse")
public record ClickHouseProperties(
		String url,
		String username,
		String password,
		int maximumPoolSize,
		long connectionTimeoutMs,
		boolean schemaInitializationEnabled,
		String schemaLocation) {
}
