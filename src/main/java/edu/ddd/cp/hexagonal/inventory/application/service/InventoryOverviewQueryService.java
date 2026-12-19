package edu.ddd.cp.hexagonal.inventory.application.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import edu.ddd.cp.hexagonal.inventory.application.port.in.QueryInventoryUseCase;
import edu.ddd.cp.hexagonal.inventory.application.port.out.InventoryCountRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.ProductStockRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.RestaurantCalendarPort;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockAlertRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockBatchRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockMovementRepository;
import edu.ddd.cp.hexagonal.inventory.application.query.InventoryOverview;
import edu.ddd.cp.hexagonal.inventory.domain.InventoryCount;
import edu.ddd.cp.hexagonal.inventory.domain.InventoryCountLine;
import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;
import edu.ddd.cp.hexagonal.inventory.domain.StockAlert;
import edu.ddd.cp.hexagonal.inventory.domain.StockBatch;
import edu.ddd.cp.shared.kernel.Quantity;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryOverviewQueryService implements QueryInventoryUseCase {

	private final ProductStockRepository productRepository;

	private final StockBatchRepository stockBatchRepository;

	private final StockMovementRepository stockMovementRepository;

	private final InventoryCountRepository inventoryCountRepository;

	private final StockAlertRepository stockAlertRepository;

	private final RestaurantCalendarPort calendar;

	public InventoryOverviewQueryService(ProductStockRepository productRepository,
			StockBatchRepository stockBatchRepository, StockMovementRepository stockMovementRepository,
			InventoryCountRepository inventoryCountRepository, StockAlertRepository stockAlertRepository,
			RestaurantCalendarPort calendar) {
		this.productRepository = productRepository;
		this.stockBatchRepository = stockBatchRepository;
		this.stockMovementRepository = stockMovementRepository;
		this.inventoryCountRepository = inventoryCountRepository;
		this.stockAlertRepository = stockAlertRepository;
		this.calendar = calendar;
	}

	@Override
	@Transactional(readOnly = true)
	public InventoryOverview getOverview() {
		LocalDate today = calendar.today();
		List<ProductStock> products = productRepository.findAllOrdered();
		Map<UUID, ProductStock> productById = products.stream()
			.collect(Collectors.toMap(ProductStock::id, Function.identity()));
		List<StockBatch> batches = stockBatchRepository.findAllOrdered();
		Map<UUID, StockBatch> batchById = batches.stream()
			.collect(Collectors.toMap(StockBatch::id, Function.identity()));

		Map<UUID, BigDecimal> availableByProduct = new HashMap<>();
		Map<UUID, BigDecimal> remainingByProduct = new HashMap<>();
		for (StockBatch batch : batches) {
			remainingByProduct.merge(batch.productId(), batch.quantityRemaining(), BigDecimal::add);
			if (batch.isAvailable(today)) {
				availableByProduct.merge(batch.productId(), batch.quantityRemaining(), BigDecimal::add);
			}
		}

		List<InventoryOverview.ProductRow> productRows = products.stream()
			.map(product -> {
				BigDecimal available = availableByProduct.getOrDefault(product.id(), Quantity.ZERO);
				BigDecimal totalRemaining = remainingByProduct.getOrDefault(product.id(), Quantity.ZERO);
				return new InventoryOverview.ProductRow(product.id(), product.name(), product.unit(),
						product.criticalLevel(), product.stockVersion(), available, totalRemaining,
						product.isCriticalAt(available));
			})
			.toList();

		List<InventoryOverview.BatchRow> batchRows = batches.stream()
			.map(batch -> {
				ProductStock product = productById.get(batch.productId());
				return new InventoryOverview.BatchRow(batch.id(), batch.productId(),
						product != null ? product.name() : "", product != null ? product.unit() : "",
						batch.purchaseOrderLineId(), batch.quantityReceived(), batch.quantityRemaining(),
						batch.expiryDate(), batch.receivedAt(), batch.isExpired(today), batch.isAvailable(today));
			})
			.toList();

		List<InventoryOverview.MovementRow> movementRows = stockMovementRepository.findAllRecentFirst()
			.stream()
			.map(movement -> {
				ProductStock product = productById.get(movement.productId());
				return new InventoryOverview.MovementRow(movement.id(), movement.batchId(), movement.productId(),
						product != null ? product.name() : "", movement.kind().name(), movement.quantityDelta(),
						movement.occurredAt(), movement.causeId());
			})
			.toList();

		List<InventoryOverview.CountRow> countRows = inventoryCountRepository.findAllNewestFirst()
			.stream()
			.map(count -> new InventoryOverview.CountRow(count.id(), count.status().name(), count.createdAt(),
					count.completedAt(), count.lines()
						.stream()
						.map(line -> {
							StockBatch batch = batchById.get(line.batchId());
							ProductStock product = batch != null ? productById.get(batch.productId()) : null;
							return new InventoryOverview.CountLineRow(line.id(), line.batchId(),
									product != null ? product.name() : "", line.snapshotQty(), line.countedQty(),
									line.stockVersion(), line.adjustmentDelta());
						})
						.toList()))
			.toList();

		List<InventoryOverview.AlertRow> alertRows = stockAlertRepository.findAllNewestFirst()
			.stream()
			.map(alert -> {
				ProductStock product = productById.get(alert.productId());
				BigDecimal available = availableByProduct.getOrDefault(alert.productId(), Quantity.ZERO);
				return new InventoryOverview.AlertRow(alert.id(), alert.productId(),
						product != null ? product.name() : "", product != null ? product.unit() : "",
						alert.status().name(), alert.openedAt(), alert.closedAt(),
						alert.decision() != null ? alert.decision().name() : null, alert.decisionComment(),
						available, product != null ? product.criticalLevel() : Quantity.ZERO);
			})
			.toList();

		return new InventoryOverview(today, productRows, batchRows, movementRows, countRows, alertRows);
	}

}
