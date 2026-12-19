package edu.ddd.cp.hexagonal.orders.application.command;

import java.util.UUID;

public record ChangeCustomerOrderLineQuantityCommand(UUID orderId, UUID lineId, int quantity) {
}
