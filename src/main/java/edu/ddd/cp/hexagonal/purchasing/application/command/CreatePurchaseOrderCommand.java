package edu.ddd.cp.hexagonal.purchasing.application.command;

import java.util.UUID;

public record CreatePurchaseOrderCommand(UUID supplierId) {
}
