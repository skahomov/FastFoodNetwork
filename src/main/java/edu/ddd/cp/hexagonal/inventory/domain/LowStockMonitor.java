package edu.ddd.cp.hexagonal.inventory.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Pure domain service implementing the low-stock policy. Returns alerts that must be
 * persisted: a newly opened alert when available <= critical level and no OPEN alert
 * exists, or existing alerts closed after stock rises above the critical level.
 */
public final class LowStockMonitor {

	private LowStockMonitor() {
	}

	public static List<StockAlert> evaluate(ProductStock product, BigDecimal available,
			List<StockAlert> existingAlerts, Instant now) {
		List<StockAlert> changed = new ArrayList<>();
		if (product.isCriticalAt(available)) {
			boolean hasOpen = existingAlerts.stream().anyMatch(alert -> alert.status() == AlertStatus.OPEN);
			if (!hasOpen) {
				changed.add(StockAlert.open(UUID.randomUUID(), product.id(), now));
			}
		}
		else {
			for (StockAlert alert : existingAlerts) {
				if (alert.status() != AlertStatus.CLOSED) {
					alert.close(now);
					changed.add(alert);
				}
			}
		}
		return changed;
	}

}
