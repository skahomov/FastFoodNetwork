package edu.ddd.cp.hexagonal.orders.application.port.out;

import java.time.Instant;

public interface OrderCalendarPort {

	Instant now();

}
