package edu.ddd.cp.shared.analytics;

import java.math.BigDecimal;

public record CompletedOrdersReportData(long ordersCount, BigDecimal totalAmount) {
}
