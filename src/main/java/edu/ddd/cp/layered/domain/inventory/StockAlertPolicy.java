package edu.ddd.cp.layered.domain.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Low-stock policy: an OPEN alert is opened when available <= critical level and no
 * OPEN alert exists yet; once stock is above the critical level every non-closed
 * alert of the product is closed. Returns the alerts that must be persisted.
 */
public final class StockAlertPolicy {

	private StockAlertPolicy() {
	}

	public static List<StockAlert> evaluate(Product product, BigDecimal available, List<StockAlert> existingAlerts,
			Instant now) {
		List<StockAlert> changed = new ArrayList<>();
		if (product.isCriticalAt(available)) {
			boolean hasOpen = existingAlerts.stream().anyMatch(alert -> alert.getStatus() == AlertStatus.OPEN);
			if (!hasOpen) {
				changed.add(StockAlert.open(UUID.randomUUID(), product.getId(), now));
			}
		}
		else {
			for (StockAlert alert : existingAlerts) {
				if (alert.getStatus() != AlertStatus.CLOSED) {
					alert.close(now);
					changed.add(alert);
				}
			}
		}
		return changed;
	}

}
