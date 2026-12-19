package edu.ddd.cp.hexagonal.orders.application.port.in;

import java.util.UUID;

import edu.ddd.cp.hexagonal.orders.application.command.AddCustomerOrderLineCommand;
import edu.ddd.cp.hexagonal.orders.application.command.ChangeCustomerOrderLineQuantityCommand;
import edu.ddd.cp.hexagonal.orders.application.command.RemoveCustomerOrderLineCommand;

public interface ManageCustomerOrderUseCase {

	UUID createDraft();

	void addLine(AddCustomerOrderLineCommand command);

	void changeLineQuantity(ChangeCustomerOrderLineQuantityCommand command);

	void removeLine(RemoveCustomerOrderLineCommand command);

	void place(UUID orderId);

	void startPreparation(UUID orderId);

	void markLineReady(UUID orderId, UUID lineId);

	void complete(UUID orderId);

	void cancel(UUID orderId);

}
