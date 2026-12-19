package edu.ddd.cp.hexagonal.purchasing.application.port.out;

import java.util.UUID;

/**
 * Outbound port through which Purchasing asks Inventory to receive an accepted line.
 * Implemented by an adapter that calls the Inventory input port in the same transaction.
 */
public interface InventoryReceivingPort {

	UUID receive(InventoryReceiptRequest request);

}
