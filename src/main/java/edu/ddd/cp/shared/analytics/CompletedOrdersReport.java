package edu.ddd.cp.shared.analytics;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record CompletedOrdersReport(
		LocalDate from,
		LocalDate to,
		long ordersCount,
		BigDecimal totalAmount,
		String currency,
		boolean available,
		String errorMessage,
		long pendingEvents,
		String lastOutboxError,
		Instant generatedAt) {
}
