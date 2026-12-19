package edu.ddd.cp.layered.application.purchasing;

import java.math.BigDecimal;
import java.util.UUID;

public record AddPurchaseOrderLineCommand(UUID orderId, UUID productId, BigDecimal quantity) {
}
