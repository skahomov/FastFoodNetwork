package edu.ddd.cp.hexagonal.inventory.application.port.out;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Output port for restaurant time. Keeps use cases independent of the system clock
 * and replaceable with a fixed clock in tests.
 */
public interface RestaurantCalendarPort {

	LocalDate today();

	Instant now();

}
