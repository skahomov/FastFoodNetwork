package edu.ddd.cp.hexagonal.purchasing.application.port.in;

import java.math.BigDecimal;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.application.command.CreatePurchaseOrderCommand;

/**
 * Input port for creating purchase order drafts, including a draft prefilled from a
 * low-stock alert after the manager's explicit decision.
 */
public interface PurchaseOrderDraftUseCase {

	UUID createDraft(CreatePurchaseOrderCommand command);

	UUID createDraftFromAlert(UUID productId, BigDecimal suggestedQuantity, UUID supplierId);

}
