package edu.ddd.cp.hexagonal.orders.application.command;

import java.util.UUID;

public record AddCustomerOrderLineCommand(UUID orderId, UUID menuItemId, int quantity) {
}
