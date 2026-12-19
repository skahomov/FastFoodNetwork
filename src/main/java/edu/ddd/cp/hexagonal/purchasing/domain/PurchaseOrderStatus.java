package edu.ddd.cp.hexagonal.purchasing.domain;

/**
 * Lifecycle of a purchase order.
 *
 * <pre>
 * DRAFT -> SENT -> CONFIRMED -> SHIPPED -> ARRIVED -> ACCEPTED
 *             \-> REJECTED                 \-> ACCEPTED_WITH_RETURN / RETURNED
 * </pre>
 */
public enum PurchaseOrderStatus {

	DRAFT, SENT, CONFIRMED, REJECTED, SHIPPED, ARRIVED, ACCEPTED, ACCEPTED_WITH_RETURN, RETURNED;

	public boolean isInspectionFinished() {
		return this == ACCEPTED || this == ACCEPTED_WITH_RETURN || this == RETURNED;
	}

}
