package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence;

import java.util.List;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexInventoryCountEntity;
import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexInventoryCountLineEntity;
import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexProductEntity;
import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexStockAlertEntity;
import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexStockBatchEntity;
import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexStockMovementEntity;
import edu.ddd.cp.hexagonal.inventory.domain.InventoryCount;
import edu.ddd.cp.hexagonal.inventory.domain.InventoryCountLine;
import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;
import edu.ddd.cp.hexagonal.inventory.domain.StockAlert;
import edu.ddd.cp.hexagonal.inventory.domain.StockBatch;
import edu.ddd.cp.hexagonal.inventory.domain.StockMovement;

/**
 * Explicit mapping between the pure domain model and JPA persistence entities.
 */
final class InventoryPersistenceMapper {

	private InventoryPersistenceMapper() {
	}

	static ProductStock toDomain(HexProductEntity entity) {
		return new ProductStock(entity.getId(), entity.getName(), entity.getUnit(), entity.getCriticalLevel(),
				entity.getStockVersion());
	}

	static HexProductEntity toEntity(ProductStock product) {
		return new HexProductEntity(product.id(), product.name(), product.unit(), product.criticalLevel(),
				product.stockVersion());
	}

	static StockBatch toDomain(HexStockBatchEntity entity) {
		return StockBatch.restore(entity.getId(), entity.getProductId(), entity.getPurchaseOrderLineId(),
				entity.getQuantityReceived(), entity.getQuantityRemaining(), entity.getExpiryDate(),
				entity.getReceivedAt());
	}

	static HexStockBatchEntity toEntity(StockBatch batch) {
		return new HexStockBatchEntity(batch.id(), batch.productId(), batch.purchaseOrderLineId(),
				batch.quantityReceived(), batch.quantityRemaining(), batch.expiryDate(), batch.receivedAt());
	}

	static StockMovement toDomain(HexStockMovementEntity entity) {
		return StockMovement.restore(entity.getId(), entity.getBatchId(), entity.getProductId(), entity.getKind(),
				entity.getQuantityDelta(), entity.getOccurredAt(), entity.getCauseId());
	}

	static HexStockMovementEntity toEntity(StockMovement movement) {
		return new HexStockMovementEntity(movement.id(), movement.batchId(), movement.productId(), movement.kind(),
				movement.quantityDelta(), movement.occurredAt(), movement.causeId());
	}

	static InventoryCount toDomain(HexInventoryCountEntity entity) {
		List<InventoryCountLine> lines = entity.getLines()
			.stream()
			.map(line -> InventoryCountLine.restore(line.getId(), line.getBatchId(), line.getSnapshotQty(),
					line.getCountedQty(), line.getStockVersion()))
			.toList();
		return InventoryCount.restore(entity.getId(), entity.getCreatedAt(), entity.getCompletedAt(),
				entity.getStatus(), lines);
	}

	static HexInventoryCountEntity toEntity(InventoryCount count) {
		HexInventoryCountEntity entity = new HexInventoryCountEntity(count.id(), count.status(), count.createdAt(),
				count.completedAt());
		for (InventoryCountLine line : count.lines()) {
			entity.addLine(new HexInventoryCountLineEntity(line.id(), line.batchId(), line.snapshotQty(),
					line.countedQty(), line.stockVersion()));
		}
		return entity;
	}

	static StockAlert toDomain(HexStockAlertEntity entity) {
		return StockAlert.restore(entity.getId(), entity.getProductId(), entity.getStatus(), entity.getOpenedAt(),
				entity.getClosedAt(), entity.getDecision(), entity.getDecisionComment());
	}

	static HexStockAlertEntity toEntity(StockAlert alert) {
		return new HexStockAlertEntity(alert.id(), alert.productId(), alert.status(), alert.openedAt(),
				alert.closedAt(), alert.decision(), alert.decisionComment());
	}

}
