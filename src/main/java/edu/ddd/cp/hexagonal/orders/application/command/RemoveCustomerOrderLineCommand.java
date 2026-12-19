package edu.ddd.cp.hexagonal.orders.application.command;

import java.util.UUID;

public record RemoveCustomerOrderLineCommand(UUID orderId, UUID lineId) {
}
