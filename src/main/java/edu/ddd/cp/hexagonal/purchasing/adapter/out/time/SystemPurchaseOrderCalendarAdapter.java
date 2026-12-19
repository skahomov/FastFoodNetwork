package edu.ddd.cp.hexagonal.purchasing.adapter.out.time;

import java.time.Instant;

import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchaseOrderCalendarPort;
import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.springframework.stereotype.Component;

@Component("hexPurchaseOrderCalendarAdapter")
public class SystemPurchaseOrderCalendarAdapter implements PurchaseOrderCalendarPort {

	private final RestaurantCalendar calendar;

	public SystemPurchaseOrderCalendarAdapter(RestaurantCalendar calendar) {
		this.calendar = calendar;
	}

	@Override
	public Instant now() {
		return calendar.now();
	}

}
