package edu.ddd.cp.hexagonal.inventory.application.port.in;

import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.application.command.ReceiveStockCommand;

/**
 * Input port: receive a stock batch (used by the Inventory UI and, from M2, by the
 * Purchasing acceptance adapter).
 */
public interface ReceiveStockUseCase {

	UUID receive(ReceiveStockCommand command);

}
