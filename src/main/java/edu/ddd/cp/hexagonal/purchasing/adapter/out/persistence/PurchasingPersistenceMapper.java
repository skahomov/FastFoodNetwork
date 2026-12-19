package edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence;

import java.util.List;

import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity.HexPurchaseOrderEntity;
import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity.HexPurchaseOrderLineEntity;
import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity.HexPurchasingProductEntity;
import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity.HexSupplierEntity;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrder;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrderLine;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchasingProduct;
import edu.ddd.cp.hexagonal.purchasing.domain.Supplier;

/**
 * Explicit mapping between the pure Purchasing domain and JPA persistence entities.
 */
final class PurchasingPersistenceMapper {

	private PurchasingPersistenceMapper() {
	}

	static PurchaseOrder toDomain(HexPurchaseOrderEntity entity) {
		List<PurchaseOrderLine> lines = entity.getLines()
			.stream()
			.map(line -> PurchaseOrderLine.restore(line.getId(), line.getProductId(), line.getQuantity(),
					line.getStatus(), line.getRejectionReason(), line.getInspectedAt()))
			.toList();
		return PurchaseOrder.restore(entity.getId(), entity.getSupplierId(), entity.getStatus(),
				entity.getCreatedAt(), entity.getUpdatedAt(), lines);
	}

	static HexPurchaseOrderEntity toEntity(PurchaseOrder order) {
		HexPurchaseOrderEntity entity = new HexPurchaseOrderEntity(order.id(), order.supplierId(), order.status(),
				order.createdAt(), order.updatedAt());
		for (PurchaseOrderLine line : order.lines()) {
			entity.addLine(toLineEntity(line));
		}
		return entity;
	}

	static void applyToEntity(HexPurchaseOrderEntity entity, PurchaseOrder order) {
		entity.updateFrom(order.supplierId(), order.status(), order.createdAt(), order.updatedAt());
		entity.syncLines(order.lines().stream().map(PurchasingPersistenceMapper::toLineEntity).toList());
	}

	static HexPurchaseOrderLineEntity toLineEntity(PurchaseOrderLine line) {
		return new HexPurchaseOrderLineEntity(line.id(), line.productId(), line.quantity(), line.status(),
				line.rejectionReason(), line.inspectedAt());
	}

	static Supplier toDomain(HexSupplierEntity entity) {
		return new Supplier(entity.getId(), entity.getName());
	}

	static PurchasingProduct toDomain(HexPurchasingProductEntity entity) {
		return new PurchasingProduct(entity.getId(), entity.getName(), entity.getUnit(), entity.getCriticalLevel());
	}

}
