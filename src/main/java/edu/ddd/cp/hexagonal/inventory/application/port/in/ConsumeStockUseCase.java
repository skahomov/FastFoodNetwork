package edu.ddd.cp.hexagonal.inventory.application.port.in;

import edu.ddd.cp.hexagonal.inventory.application.command.ConsumeStockCommand;

public interface ConsumeStockUseCase {

	void consume(ConsumeStockCommand command);

}
