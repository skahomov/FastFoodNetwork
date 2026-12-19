package edu.ddd.cp.hexagonal.purchasing.domain;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Product reference entry as known by the Purchasing domain.
 */
public record PurchasingProduct(UUID id, String name, String unit, BigDecimal criticalLevel) {
}
