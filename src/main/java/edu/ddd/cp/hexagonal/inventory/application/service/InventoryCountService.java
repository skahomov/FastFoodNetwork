package edu.ddd.cp.hexagonal.inventory.application.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import edu.ddd.cp.hexagonal.inventory.application.command.ApplyInventoryCountCommand;
import edu.ddd.cp.hexagonal.inventory.application.port.in.ManageInventoryCountUseCase;
import edu.ddd.cp.hexagonal.inventory.application.port.out.InventoryCountRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.ProductStockRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.RestaurantCalendarPort;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockBatchRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockMovementRepository;
import edu.ddd.cp.hexagonal.inventory.domain.InventoryCount;
import edu.ddd.cp.hexagonal.inventory.domain.InventoryCountLine;
import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;
import edu.ddd.cp.hexagonal.inventory.domain.StaleInventoryCountException;
import edu.ddd.cp.hexagonal.inventory.domain.StockBatch;
import edu.ddd.cp.hexagonal.inventory.domain.StockMovement;
import edu.ddd.cp.shared.kernel.BusinessRuleException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryCountService implements ManageInventoryCountUseCase {

	private final InventoryCountRepository inventoryCountRepository;

	private final ProductStockRepository productRepository;

	private final StockBatchRepository stockBatchRepository;

	private final StockMovementRepository stockMovementRepository;

	private final RestaurantCalendarPort calendar;

	private final LowStockAlertCoordinator alertCoordinator;

	public InventoryCountService(InventoryCountRepository inventoryCountRepository,
			ProductStockRepository productRepository, StockBatchRepository stockBatchRepository,
			StockMovementRepository stockMovementRepository, RestaurantCalendarPort calendar,
			LowStockAlertCoordinator alertCoordinator) {
		this.inventoryCountRepository = inventoryCountRepository;
		this.productRepository = productRepository;
		this.stockBatchRepository = stockBatchRepository;
		this.stockMovementRepository = stockMovementRepository;
		this.calendar = calendar;
		this.alertCoordinator = alertCoordinator;
	}

	@Override
	@Transactional
	public UUID startCount() {
		Instant now = calendar.now();
		List<ProductStock> products = productRepository.lockAllOrdered();
		Map<UUID, ProductStock> productById = products.stream()
			.collect(Collectors.toMap(ProductStock::id, Function.identity()));
		List<StockBatch> batches = stockBatchRepository.findAllOrdered()
			.stream()
			.filter(batch -> batch.quantityRemaining().signum() > 0)
			.toList();
		if (batches.isEmpty()) {
			throw new BusinessRuleException("Нет партий с остатком для инвентаризации");
		}
		List<InventoryCountLine> lines = new ArrayList<>();
		for (StockBatch batch : batches) {
			ProductStock product = productById.get(batch.productId());
			if (product == null) {
				throw new BusinessRuleException("Не найден продукт партии " + batch.id());
			}
			lines.add(InventoryCountLine.snapshot(UUID.randomUUID(), batch.id(), batch.quantityRemaining(),
					product.stockVersion()));
		}
		InventoryCount count = InventoryCount.start(UUID.randomUUID(), now, lines);
		inventoryCountRepository.save(count);
		return count.id();
	}

	@Override
	@Transactional(noRollbackFor = StaleInventoryCountException.class)
	public void applyCount(ApplyInventoryCountCommand command) {
		if (command.countId() == null) {
			throw new BusinessRuleException("Не выбрана инвентаризация");
		}
		Instant now = calendar.now();
		InventoryCount count = inventoryCountRepository.lockById(command.countId())
			.orElseThrow(() -> new BusinessRuleException("Инвентаризация не найдена"));
		count.ensureInProgress();

		List<ProductStock> products = productRepository.lockAllOrdered();
		Map<UUID, ProductStock> productById = products.stream()
			.collect(Collectors.toMap(ProductStock::id, Function.identity()));
		List<InventoryCountLine> lines = count.lines();

		Map<UUID, StockBatch> batchById = new HashMap<>();
		List<UUID> sortedBatchIds = lines.stream().map(InventoryCountLine::batchId).sorted().toList();
		for (UUID batchId : sortedBatchIds) {
			StockBatch batch = stockBatchRepository.lockById(batchId)
				.orElseThrow(() -> new BusinessRuleException("Партия инвентаризации не найдена"));
			batchById.put(batchId, batch);
		}

		try {
			for (InventoryCountLine line : lines) {
				StockBatch batch = batchById.get(line.batchId());
				ProductStock product = productById.get(batch.productId());
				if (product == null) {
					throw new BusinessRuleException("Не найден продукт партии " + batch.id());
				}
				product.ensureVersion(line.stockVersion());
			}
		}
		catch (StaleInventoryCountException ex) {
			count.markStale(now);
			inventoryCountRepository.save(count);
			throw ex;
		}

		for (Map.Entry<UUID, BigDecimal> entry : command.countedByBatchId().entrySet()) {
			count.lineForBatch(entry.getKey()).changeCountedTo(entry.getValue());
		}

		Set<UUID> affectedProducts = new HashSet<>();
		for (InventoryCountLine line : lines) {
			StockBatch batch = batchById.get(line.batchId());
			BigDecimal delta = batch.adjustTo(line.countedQty());
			if (delta.signum() != 0) {
				stockBatchRepository.save(batch);
				stockMovementRepository.save(StockMovement.inventoryAdjustment(UUID.randomUUID(), batch.id(),
						batch.productId(), delta, now, count.id()));
				affectedProducts.add(batch.productId());
			}
		}
		for (UUID productId : affectedProducts.stream().sorted().toList()) {
			ProductStock product = productById.get(productId);
			product.registerStockChange();
			productRepository.save(product);
			alertCoordinator.refresh(product, now);
		}
		count.markApplied(now);
		inventoryCountRepository.save(count);
	}

}
