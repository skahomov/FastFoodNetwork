package edu.ddd.cp.layered.application.inventory;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Applies an inventory count. The map contains counted quantities by batch id for the
 * lines the user has changed; omitted lines keep their snapshot quantity.
 */
public record ApplyInventoryCountCommand(UUID countId, Map<UUID, BigDecimal> countedByBatchId) {

	public ApplyInventoryCountCommand {
		countedByBatchId = countedByBatchId == null ? Map.of() : Map.copyOf(countedByBatchId);
	}

}
