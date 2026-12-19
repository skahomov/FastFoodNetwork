package edu.ddd.cp.hexagonal.purchasing.adapter.out.inventory;

import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.application.command.ReceiveStockCommand;
import edu.ddd.cp.hexagonal.inventory.application.port.in.ReceiveStockUseCase;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.InventoryReceiptRequest;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.InventoryReceivingPort;

import org.springframework.stereotype.Component;

/**
 * Outbound adapter of Purchasing that delivers accepted lines to Inventory through
 * the Inventory input port. It runs inside the acceptance transaction, so the stock
 * receipt and the inspection decision commit or roll back together.
 */
@Component("hexInventoryReceivingAdapter")
public class InventoryReceivingAdapter implements InventoryReceivingPort {

	private final ReceiveStockUseCase receiveStockUseCase;

	public InventoryReceivingAdapter(ReceiveStockUseCase receiveStockUseCase) {
		this.receiveStockUseCase = receiveStockUseCase;
	}

	@Override
	public UUID receive(InventoryReceiptRequest request) {
		return receiveStockUseCase.receive(new ReceiveStockCommand(request.productId(), request.quantity(),
				request.expiryDate(), request.purchaseOrderLineId()));
	}

}
