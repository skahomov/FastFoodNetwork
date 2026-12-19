package edu.ddd.cp.shared.analytics;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import edu.ddd.cp.config.AnalyticsProperties;
import edu.ddd.cp.config.RestaurantProperties;
import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Reporting query. The figures come from ClickHouse only; PostgreSQL is used solely
 * for outbox health information. This is not CQRS: operational commands and queries
 * still use PostgreSQL and the domain model.
 */
@Service
public class CompletedOrdersReportService {

	private static final Logger log = LoggerFactory.getLogger(CompletedOrdersReportService.class);

	private final ClickHouseGateway clickHouseGateway;
	private final AnalyticsOutboxStatusRepository outboxStatusRepository;
	private final RestaurantCalendar calendar;
	private final RestaurantProperties restaurantProperties;
	private final AnalyticsProperties analyticsProperties;

	public CompletedOrdersReportService(
			ClickHouseGateway clickHouseGateway,
			AnalyticsOutboxStatusRepository outboxStatusRepository,
			RestaurantCalendar calendar,
			RestaurantProperties restaurantProperties,
			AnalyticsProperties analyticsProperties) {
		this.clickHouseGateway = clickHouseGateway;
		this.outboxStatusRepository = outboxStatusRepository;
		this.calendar = calendar;
		this.restaurantProperties = restaurantProperties;
		this.analyticsProperties = analyticsProperties;
	}

	public CompletedOrdersReport load(LocalDate requestedFrom, LocalDate requestedTo) {
		LocalDate to = requestedTo != null ? requestedTo : calendar.today();
		LocalDate from = requestedFrom != null ? requestedFrom : to.withDayOfMonth(1);
		validatePeriod(from, to);

		OutboxStatus outboxStatus = outboxStatusRepository.currentStatus();
		Instant generatedAt = calendar.now();
		String currency = restaurantProperties.currency();
		try {
			CompletedOrdersReportData data = clickHouseGateway.queryCompletedOrders(
					calendar.startOfDay(from), calendar.startOfNextDay(to));
			return new CompletedOrdersReport(from, to, data.ordersCount(), data.totalAmount(), currency,
					true, null, outboxStatus.pendingEvents(), outboxStatus.lastError(), generatedAt);
		}
		catch (ClickHouseUnavailableException ex) {
			log.warn("Completed orders report is unavailable: {}", ex.getMessage());
			return new CompletedOrdersReport(from, to, 0, BigDecimal.ZERO, currency, false,
					"Аналитическое хранилище недоступно. Операционные данные в PostgreSQL не затронуты.",
					outboxStatus.pendingEvents(), outboxStatus.lastError(), generatedAt);
		}
	}

	private void validatePeriod(LocalDate from, LocalDate to) {
		if (from.isAfter(to)) {
			throw new IllegalArgumentException("Дата начала периода не может быть позже даты окончания.");
		}
		long days = ChronoUnit.DAYS.between(from, to) + 1;
		if (days > analyticsProperties.reportMaxPeriodDays()) {
			throw new IllegalArgumentException("Период отчёта не должен превышать "
					+ analyticsProperties.reportMaxPeriodDays() + " дней.");
		}
	}

}
