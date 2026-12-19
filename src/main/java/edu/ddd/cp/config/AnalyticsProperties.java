package edu.ddd.cp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.analytics")
public record AnalyticsProperties(
		boolean relayEnabled,
		long relayIntervalMs,
		long maxBackoffMs,
		int reportMaxPeriodDays) {
}
