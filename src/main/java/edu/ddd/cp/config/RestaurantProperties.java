package edu.ddd.cp.config;

import java.time.ZoneId;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.restaurant")
public record RestaurantProperties(String name, String timezone, String currency) {

	public ZoneId zoneId() {
		return ZoneId.of(timezone);
	}

}
