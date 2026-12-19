package edu.ddd.cp.shared.kernel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Restaurant calendar. All business dates (expiry, inventory counts, report periods)
 * are interpreted in the restaurant time zone, while instants are stored in UTC.
 */
public final class RestaurantCalendar {

	private final ZoneId zone;
	private final Clock clock;

	public RestaurantCalendar(ZoneId zone, Clock clock) {
		this.zone = zone;
		this.clock = clock;
	}

	public ZoneId zone() {
		return zone;
	}

	public LocalDate today() {
		return LocalDate.now(clock.withZone(zone));
	}

	public Instant now() {
		return clock.instant();
	}

	public ZonedDateTime nowInRestaurantZone() {
		return ZonedDateTime.now(clock.withZone(zone));
	}

	public Instant startOfDay(LocalDate date) {
		return date.atStartOfDay(zone).toInstant();
	}

	public Instant startOfNextDay(LocalDate date) {
		return date.plusDays(1).atStartOfDay(zone).toInstant();
	}

}
