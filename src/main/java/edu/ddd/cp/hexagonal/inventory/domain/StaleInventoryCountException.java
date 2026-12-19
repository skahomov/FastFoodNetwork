package edu.ddd.cp.hexagonal.inventory.domain;

import edu.ddd.cp.shared.kernel.BusinessRuleException;

/**
 * Stock of a product changed after the inventory snapshot was taken. The count is
 * marked STALE and the adjustment is rejected; the exception is non-rollback at the
 * use-case boundary so the STALE status is committed.
 */
public class StaleInventoryCountException extends BusinessRuleException {

	public StaleInventoryCountException(String message) {
		super(message);
	}

}
