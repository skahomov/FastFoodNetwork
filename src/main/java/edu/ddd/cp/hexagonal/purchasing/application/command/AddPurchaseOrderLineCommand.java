package edu.ddd.cp.hexagonal.purchasing.application.command;

import java.math.BigDecimal;
import java.util.UUID;

public record AddPurchaseOrderLineCommand(UUID orderId, UUID productId, BigDecimal quantity) {
}
