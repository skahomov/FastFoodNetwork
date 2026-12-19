package edu.ddd.cp.hexagonal.inventory.adapter.out.purchasing;

import java.math.BigDecimal;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.application.port.out.PurchaseOrderDraftPort;
import edu.ddd.cp.hexagonal.purchasing.application.port.in.PurchaseOrderDraftUseCase;

import org.springframework.stereotype.Component;

/**
 * Outbound adapter of Inventory that calls the Purchasing input port. It runs in the
 * alert decision transaction, so the decision and the draft order commit together.
 */
@Component("hexPurchaseOrderDraftAdapter")
public class PurchaseOrderDraftAdapter implements PurchaseOrderDraftPort {

	private final PurchaseOrderDraftUseCase purchaseOrderDraftUseCase;

	public PurchaseOrderDraftAdapter(PurchaseOrderDraftUseCase purchaseOrderDraftUseCase) {
		this.purchaseOrderDraftUseCase = purchaseOrderDraftUseCase;
	}

	@Override
	public UUID createDraftForAlert(UUID productId, BigDecimal suggestedQuantity, UUID supplierId) {
		return purchaseOrderDraftUseCase.createDraftFromAlert(productId, suggestedQuantity, supplierId);
	}

}
