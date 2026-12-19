package edu.ddd.cp.config;

import java.time.Clock;

import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CoreConfig {

	@Bean
	public Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	public RestaurantCalendar restaurantCalendar(RestaurantProperties properties, Clock clock) {
		return new RestaurantCalendar(properties.zoneId(), clock);
	}

}
