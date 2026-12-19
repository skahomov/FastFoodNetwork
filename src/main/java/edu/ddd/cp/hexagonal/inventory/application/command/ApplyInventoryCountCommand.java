package edu.ddd.cp.hexagonal.inventory.application.command;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * Command to apply an inventory count. Omitted batches keep their snapshot quantity.
 */
public record ApplyInventoryCountCommand(UUID countId, Map<UUID, BigDecimal> countedByBatchId) {

	public ApplyInventoryCountCommand {
		countedByBatchId = countedByBatchId == null ? Map.of() : Map.copyOf(countedByBatchId);
	}

}
