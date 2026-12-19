package edu.ddd.cp.hexagonal.inventory.adapter.out.time;

import java.time.Instant;
import java.time.LocalDate;

import edu.ddd.cp.hexagonal.inventory.application.port.out.RestaurantCalendarPort;
import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.springframework.stereotype.Component;

/**
 * Adapter that exposes the shared restaurant calendar through the hexagonal
 * Inventory output port. Unit tests replace it with a fixed fake clock.
 */
@Component
public class SystemRestaurantCalendarAdapter implements RestaurantCalendarPort {

	private final RestaurantCalendar calendar;

	public SystemRestaurantCalendarAdapter(RestaurantCalendar calendar) {
		this.calendar = calendar;
	}

	@Override
	public LocalDate today() {
		return calendar.today();
	}

	@Override
	public Instant now() {
		return calendar.now();
	}

}
