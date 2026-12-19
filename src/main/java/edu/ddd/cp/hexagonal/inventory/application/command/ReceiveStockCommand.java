package edu.ddd.cp.hexagonal.inventory.application.command;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ReceiveStockCommand(UUID productId, BigDecimal quantity, LocalDate expiryDate,
		UUID purchaseOrderLineId) {
}
