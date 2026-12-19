package edu.ddd.cp.hexagonal.purchasing.application.port.in;

import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.application.command.AddPurchaseOrderLineCommand;

public interface PurchaseOrderLifecycleUseCase {

	void addLine(AddPurchaseOrderLineCommand command);

	void removeLine(UUID orderId, UUID lineId);

	void send(UUID orderId);

	void confirm(UUID orderId);

	void reject(UUID orderId);

	void ship(UUID orderId);

	void arrive(UUID orderId);

}
