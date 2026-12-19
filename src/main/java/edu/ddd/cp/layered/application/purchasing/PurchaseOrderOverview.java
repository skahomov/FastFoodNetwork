package edu.ddd.cp.layered.application.purchasing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read model of the Purchasing screen returned by the application layer.
 */
public record PurchaseOrderOverview(List<SupplierRow> suppliers, List<ProductRow> products, List<OrderRow> orders) {

	public record SupplierRow(UUID id, String name) {
	}

	public record ProductRow(UUID id, String name, String unit, BigDecimal criticalLevel) {
	}

	public record OrderRow(UUID id, UUID supplierId, String supplierName, String status, Instant createdAt,
			Instant updatedAt, List<LineRow> lines) {
	}

	public record LineRow(UUID id, UUID productId, String productName, String unit, BigDecimal quantity,
			String status, String rejectionReason, Instant inspectedAt) {
	}

}
