package edu.ddd.cp.hexagonal.purchasing.application.command;

import java.util.List;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrderLineDecision;

public record InspectPurchaseOrderCommand(UUID orderId, List<PurchaseOrderLineDecision> lines) {
}
