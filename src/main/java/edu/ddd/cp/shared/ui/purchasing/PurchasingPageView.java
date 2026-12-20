package edu.ddd.cp.shared.ui.purchasing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Shared view model of the Purchasing page. Both architecture slices map their own
 * application read models into this shape, so a single Thymeleaf template can render
 * either slice. Templates use ${purchasing.suppliers}, ${purchasing.products},
 * ${purchasing.orders} (and the direct ${suppliers}, ${products}, ${orders} aliases).
 */
public record PurchasingPageView(List<SupplierRow> suppliers, List<ProductRow> products, List<OrderRow> orders) {

	public record SupplierRow(UUID id, String name) {
	}

	public record ProductRow(UUID id, String name, String unit, BigDecimal criticalLevel) {
	}

	public record OrderRow(UUID id, int number, UUID supplierId, String supplierName, String status,
			Instant createdAt, Instant updatedAt, List<LineRow> lines) {
	}

	public record LineRow(UUID id, UUID productId, String productName, String unit, BigDecimal quantity,
			String status, String rejectionReason, Instant inspectedAt) {
	}

}
