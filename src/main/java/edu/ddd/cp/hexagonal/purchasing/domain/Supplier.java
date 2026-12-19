package edu.ddd.cp.hexagonal.purchasing.domain;

import java.util.UUID;

/**
 * Supplier reference entry as known by the Purchasing domain.
 */
public record Supplier(UUID id, String name) {
}
