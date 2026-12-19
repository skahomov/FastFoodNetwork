package edu.ddd.cp.layered.domain.orders;

/**
 * Lifecycle of a customer order.
 *
 * <pre>
 * DRAFT -> PLACED -> IN_PREPARATION -> READY -> COMPLETED
 *    \-> CANCELLED  \-> CANCELLED
 * </pre>
 */
public enum CustomerOrderStatus {

	DRAFT, PLACED, IN_PREPARATION, READY, COMPLETED, CANCELLED

}
