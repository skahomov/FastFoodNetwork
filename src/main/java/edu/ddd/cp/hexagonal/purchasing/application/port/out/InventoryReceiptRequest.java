package edu.ddd.cp.hexagonal.purchasing.application.port.out;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InventoryReceiptRequest(UUID productId, BigDecimal quantity, LocalDate expiryDate,
		UUID purchaseOrderLineId) {
}
