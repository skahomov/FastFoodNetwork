package edu.ddd.cp.layered.application.inventory;

import java.math.BigDecimal;
import java.util.UUID;

public record ConsumeStockCommand(UUID productId, BigDecimal quantity, UUID causeId) {
}
