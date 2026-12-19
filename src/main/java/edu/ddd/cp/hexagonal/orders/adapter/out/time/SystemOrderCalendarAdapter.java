package edu.ddd.cp.hexagonal.orders.adapter.out.time;

import java.time.Instant;

import edu.ddd.cp.hexagonal.orders.application.port.out.OrderCalendarPort;
import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.springframework.stereotype.Component;

@Component("hexOrderCalendarAdapter")
public class SystemOrderCalendarAdapter implements OrderCalendarPort {

	private final RestaurantCalendar calendar;

	public SystemOrderCalendarAdapter(RestaurantCalendar calendar) {
		this.calendar = calendar;
	}

	@Override
	public Instant now() {
		return calendar.now();
	}

}
