package edu.ddd.cp.shared.ui.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Shared view model of the Inventory page. Both architecture slices map their own
 * application read models into this shape, so a single Thymeleaf template can render
 * either slice. Templates use ${inventory.products}, ${inventory.batches},
 * ${inventory.movements}, ${inventory.counts}, ${inventory.alerts} and ${today}.
 */
public record InventoryPageView(LocalDate today, List<ProductRow> products, List<BatchRow> batches,
		List<MovementRow> movements, List<CountRow> counts, List<AlertRow> alerts) {

	public record ProductRow(UUID id, String name, String unit, BigDecimal criticalLevel, int stockVersion,
			BigDecimal available, BigDecimal totalRemaining, boolean lowStock) {
	}

	public record BatchRow(UUID id, UUID productId, String productName, String unit, UUID purchaseOrderLineId,
			BigDecimal quantityReceived, BigDecimal quantityRemaining, LocalDate expiryDate, Instant receivedAt,
			boolean expired, boolean available) {
	}

	public record MovementRow(UUID id, UUID batchId, String batchLabel, UUID productId, String productName,
			String kind, BigDecimal quantityDelta, Instant occurredAt, UUID causeId) {
	}

	public record CountRow(UUID id, String status, Instant createdAt, Instant completedAt, List<CountLineRow> lines) {
	}

	public record CountLineRow(UUID id, UUID batchId, String batchLabel, String productName,
			BigDecimal snapshotQty, BigDecimal countedQty, int stockVersion, BigDecimal delta) {
	}

	public record AlertRow(UUID id, UUID productId, String productName, String unit, String status, Instant openedAt,
			Instant closedAt, String decision, String decisionComment, BigDecimal available,
			BigDecimal criticalLevel) {
	}

}
