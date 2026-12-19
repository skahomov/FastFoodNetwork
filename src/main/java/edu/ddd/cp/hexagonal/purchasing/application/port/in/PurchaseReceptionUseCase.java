package edu.ddd.cp.hexagonal.purchasing.application.port.in;

import edu.ddd.cp.hexagonal.purchasing.application.command.InspectPurchaseOrderCommand;

public interface PurchaseReceptionUseCase {

	void accept(InspectPurchaseOrderCommand command);

}
