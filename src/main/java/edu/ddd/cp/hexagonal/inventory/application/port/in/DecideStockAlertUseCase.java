package edu.ddd.cp.hexagonal.inventory.application.port.in;

import edu.ddd.cp.hexagonal.inventory.application.command.DecideStockAlertCommand;

public interface DecideStockAlertUseCase {

	void decide(DecideStockAlertCommand command);

}
