package edu.ddd.cp.layered.application.purchasing;

import java.util.UUID;

public record CreatePurchaseOrderCommand(UUID supplierId) {
}
