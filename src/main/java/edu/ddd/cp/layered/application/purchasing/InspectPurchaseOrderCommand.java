package edu.ddd.cp.layered.application.purchasing;

import java.util.List;
import java.util.UUID;

import edu.ddd.cp.layered.domain.purchasing.PurchaseOrderLineDecision;

public record InspectPurchaseOrderCommand(UUID orderId, List<PurchaseOrderLineDecision> lines) {
}
