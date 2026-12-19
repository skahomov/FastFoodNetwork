package edu.ddd.cp.hexagonal.inventory.application.port.out;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Outbound port through which Inventory asks Purchasing to create a draft purchase
 * order after the manager explicitly chose "Создать черновик закупки".
 */
public interface PurchaseOrderDraftPort {

	UUID createDraftForAlert(UUID productId, BigDecimal suggestedQuantity, UUID supplierId);

}
