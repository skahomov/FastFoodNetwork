package edu.ddd.cp.hexagonal.inventory.application.command;

import java.math.BigDecimal;
import java.util.UUID;

public record ConsumeStockCommand(UUID productId, BigDecimal quantity, UUID causeId) {
}
