package edu.ddd.cp.layered.domain.inventory;

import edu.ddd.cp.shared.kernel.BusinessRuleException;

/**
 * The stock changed after the inventory snapshot was taken. The count is marked STALE;
 * this exception is configured as non-rollback so that the STALE status is persisted.
 */
public class StaleInventoryCountException extends BusinessRuleException {

	public StaleInventoryCountException(String message) {
		super(message);
	}

}
