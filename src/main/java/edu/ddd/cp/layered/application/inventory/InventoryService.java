package edu.ddd.cp.layered.application.inventory;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import edu.ddd.cp.layered.application.purchasing.PurchaseOrderService;
import edu.ddd.cp.layered.domain.inventory.AlertDecision;
import edu.ddd.cp.layered.domain.inventory.FefoConsumption;
import edu.ddd.cp.layered.domain.inventory.InventoryCount;
import edu.ddd.cp.layered.domain.inventory.InventoryCountLine;
import edu.ddd.cp.layered.domain.inventory.Product;
import edu.ddd.cp.layered.domain.inventory.StaleInventoryCountException;
import edu.ddd.cp.layered.domain.inventory.StockAlert;
import edu.ddd.cp.layered.domain.inventory.StockAlertPolicy;
import edu.ddd.cp.layered.domain.inventory.StockBatch;
import edu.ddd.cp.layered.domain.inventory.StockMovement;
import edu.ddd.cp.layered.infrastructure.inventory.InventoryCountRepository;
import edu.ddd.cp.layered.infrastructure.inventory.ProductRepository;
import edu.ddd.cp.layered.infrastructure.inventory.StockAlertRepository;
import edu.ddd.cp.layered.infrastructure.inventory.StockBatchRepository;
import edu.ddd.cp.layered.infrastructure.inventory.StockMovementRepository;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;
import edu.ddd.cp.shared.kernel.RestaurantCalendar;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service of the Inventory context in the layered implementation.
 * It orchestrates repositories, locks the product row before its batches and keeps
 * the transaction boundary around every stock scenario.
 */
@Service
public class InventoryService {

	private final ProductRepository productRepository;

	private final StockBatchRepository stockBatchRepository;

	private final StockMovementRepository stockMovementRepository;

	private final InventoryCountRepository inventoryCountRepository;

	private final StockAlertRepository stockAlertRepository;

	private final RestaurantCalendar calendar;

	private final PurchaseOrderService purchaseOrderService;

	public InventoryService(ProductRepository productRepository, StockBatchRepository stockBatchRepository,
			StockMovementRepository stockMovementRepository, InventoryCountRepository inventoryCountRepository,
			StockAlertRepository stockAlertRepository, RestaurantCalendar calendar,
			PurchaseOrderService purchaseOrderService) {
		this.productRepository = productRepository;
		this.stockBatchRepository = stockBatchRepository;
		this.stockMovementRepository = stockMovementRepository;
		this.inventoryCountRepository = inventoryCountRepository;
		this.stockAlertRepository = stockAlertRepository;
		this.calendar = calendar;
		this.purchaseOrderService = purchaseOrderService;
	}

	@Transactional
	public UUID receive(ReceiveStockCommand command) {
		if (command.productId() == null) {
			throw new BusinessRuleException("Не выбран продукт");
		}
		BigDecimal quantity = Quantity.requirePositive(command.quantity(),
				"Количество поступления должно быть положительным");
		if (command.expiryDate() == null) {
			throw new BusinessRuleException("Укажите срок годности партии");
		}
		Product product = lockProduct(command.productId());

		if (command.purchaseOrderLineId() != null) {
			Optional<StockBatch> existing = stockBatchRepository
				.findByPurchaseOrderLineId(command.purchaseOrderLineId());
			if (existing.isPresent()) {
				if (!existing.get().getProductId().equals(product.getId())) {
					throw new BusinessRuleException("Строка поставки относится к другому продукту");
				}
				if (!existing.get().getExpiryDate().equals(command.expiryDate())) {
					throw new BusinessRuleException("Строка поставки уже принята с другим сроком годности");
				}
				return existing.get().getId();
			}
		}

		Instant now = calendar.now();
		StockBatch batch = StockBatch.receive(UUID.randomUUID(), product.getId(), command.purchaseOrderLineId(),
				quantity, command.expiryDate(), now);
		stockBatchRepository.save(batch);
		stockMovementRepository.save(StockMovement.receipt(UUID.randomUUID(), batch.getId(), product.getId(),
				quantity, now));
		product.registerStockChange();
		productRepository.save(product);
		refreshAlert(product, now);
		return batch.getId();
	}

	@Transactional
	public List<FefoConsumption.Allocation> consume(ConsumeStockCommand command) {
		if (command.productId() == null) {
			throw new BusinessRuleException("Не выбран продукт");
		}
		BigDecimal quantity = Quantity.requirePositive(command.quantity(), "Количество расхода должно быть положительным");
		Product product = lockProduct(command.productId());
		Instant now = calendar.now();
		List<StockBatch> batches = stockBatchRepository.lockByProductId(product.getId());
		List<FefoConsumption.Allocation> allocations = FefoConsumption.consume(batches, quantity, calendar.today());

		stockBatchRepository.saveAll(batches);
		for (FefoConsumption.Allocation allocation : allocations) {
			stockMovementRepository.save(StockMovement.consumption(UUID.randomUUID(), allocation.batchId(),
					allocation.productId(), allocation.quantity(), now, command.causeId()));
		}
		product.registerStockChange();
		productRepository.save(product);
		refreshAlert(product, now);
		return allocations;
	}

	@Transactional
	public int writeOffExpired() {
		LocalDate today = calendar.today();
		Instant now = calendar.now();
		List<Product> products = productRepository.lockAllOrdered();
		Map<UUID, Product> productById = products.stream()
			.collect(Collectors.toMap(Product::getId, Function.identity()));
		List<StockBatch> expired = stockBatchRepository.lockExpired(today);

		Map<UUID, List<StockBatch>> byProduct = expired.stream()
			.collect(Collectors.groupingBy(StockBatch::getProductId, LinkedHashMap::new, Collectors.toList()));
		int writtenOff = 0;
		for (Map.Entry<UUID, List<StockBatch>> entry : byProduct.entrySet()) {
			Product product = productById.get(entry.getKey());
			if (product == null) {
				continue;
			}
			boolean changed = false;
			for (StockBatch batch : entry.getValue()) {
				Optional<BigDecimal> delta = batch.writeOffExpired(today);
				if (delta.isPresent()) {
					changed = true;
					writtenOff++;
					stockMovementRepository.save(StockMovement.expiryWriteOff(UUID.randomUUID(), batch.getId(),
							batch.getProductId(), delta.get(), now));
				}
			}
			if (changed) {
				stockBatchRepository.saveAll(entry.getValue());
				product.registerStockChange();
				productRepository.save(product);
				refreshAlert(product, now);
			}
		}
		return writtenOff;
	}

	@Transactional
	public UUID startInventoryCount() {
		Instant now = calendar.now();
		List<Product> products = productRepository.lockAllOrdered();
		Map<UUID, Product> productById = products.stream()
			.collect(Collectors.toMap(Product::getId, Function.identity()));
		List<StockBatch> batches = stockBatchRepository.findAllByOrderByExpiryDateAscReceivedAtAscIdAsc().stream()
			.filter(batch -> batch.getQuantityRemaining().signum() > 0)
			.toList();
		if (batches.isEmpty()) {
			throw new BusinessRuleException("Нет партий с остатком для инвентаризации");
		}
		List<InventoryCountLine> lines = new ArrayList<>();
		for (StockBatch batch : batches) {
			Product product = productById.get(batch.getProductId());
			if (product == null) {
				throw new BusinessRuleException("Не найден продукт партии " + batch.getId());
			}
			lines.add(InventoryCountLine.snapshot(UUID.randomUUID(), batch.getId(), batch.getQuantityRemaining(),
					product.getStockVersion()));
		}
		InventoryCount count = InventoryCount.start(UUID.randomUUID(), now, lines);
		inventoryCountRepository.save(count);
		return count.getId();
	}

	@Transactional(noRollbackFor = StaleInventoryCountException.class)
	public void applyInventoryCount(ApplyInventoryCountCommand command) {
		if (command.countId() == null) {
			throw new BusinessRuleException("Не выбрана инвентаризация");
		}
		Instant now = calendar.now();
		InventoryCount count = inventoryCountRepository.lockById(command.countId())
			.orElseThrow(() -> new BusinessRuleException("Инвентаризация не найдена"));
		count.ensureInProgress();

		List<Product> products = productRepository.lockAllOrdered();
		Map<UUID, Product> productById = products.stream()
			.collect(Collectors.toMap(Product::getId, Function.identity()));
		List<InventoryCountLine> lines = count.getLines();

		Map<UUID, StockBatch> batchById = new HashMap<>();
		List<UUID> sortedBatchIds = lines.stream()
			.map(InventoryCountLine::getBatchId)
			.sorted()
			.toList();
		for (UUID batchId : sortedBatchIds) {
			StockBatch batch = stockBatchRepository.lockById(batchId)
				.orElseThrow(() -> new BusinessRuleException("Партия инвентаризации не найдена"));
			batchById.put(batchId, batch);
		}

		try {
			for (InventoryCountLine line : lines) {
				StockBatch batch = batchById.get(line.getBatchId());
				Product product = productById.get(batch.getProductId());
				if (product == null) {
					throw new BusinessRuleException("Не найден продукт партии " + batch.getId());
				}
				product.ensureVersion(line.getStockVersion());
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
			StockBatch batch = batchById.get(line.getBatchId());
			BigDecimal delta = batch.adjustTo(line.getCountedQty());
			if (delta.signum() != 0) {
				stockBatchRepository.save(batch);
				stockMovementRepository.save(StockMovement.inventoryAdjustment(UUID.randomUUID(), batch.getId(),
						batch.getProductId(), delta, now, count.getId()));
				affectedProducts.add(batch.getProductId());
			}
		}
		for (UUID productId : affectedProducts.stream().sorted().toList()) {
			Product product = productById.get(productId);
			product.registerStockChange();
			productRepository.save(product);
			refreshAlert(product, now);
		}
		count.markApplied(now);
		inventoryCountRepository.save(count);
	}

	@Transactional
	public void decideAlert(DecideStockAlertCommand command) {
		if (command.alertId() == null) {
			throw new BusinessRuleException("Не выбрано уведомление");
		}
		StockAlert alert = stockAlertRepository.lockById(command.alertId())
			.orElseThrow(() -> new BusinessRuleException("Уведомление о дефиците не найдено"));
		alert.decide(command.decision(), command.comment());
		stockAlertRepository.save(alert);
		if (alert.getDecision() == AlertDecision.PURCHASE) {
			Product product = productRepository.findById(alert.getProductId())
				.orElseThrow(() -> new BusinessRuleException("Продукт уведомления не найден"));
			BigDecimal suggestedQuantity = product.getCriticalLevel().signum() > 0 ? product.getCriticalLevel()
					: BigDecimal.ONE;
			purchaseOrderService.createDraftFromAlert(product.getId(), suggestedQuantity, null);
		}
	}

	@Transactional(readOnly = true)
	public InventoryOverview getOverview() {
		LocalDate today = calendar.today();
		List<Product> products = productRepository.findAllByOrderByNameAsc();
		Map<UUID, Product> productById = products.stream()
			.collect(Collectors.toMap(Product::getId, Function.identity()));
		List<StockBatch> batches = stockBatchRepository.findAllByOrderByExpiryDateAscReceivedAtAscIdAsc();
		Map<UUID, StockBatch> batchById = batches.stream()
			.collect(Collectors.toMap(StockBatch::getId, Function.identity()));

		Map<UUID, BigDecimal> availableByProduct = new HashMap<>();
		Map<UUID, BigDecimal> remainingByProduct = new HashMap<>();
		for (StockBatch batch : batches) {
			remainingByProduct.merge(batch.getProductId(), batch.getQuantityRemaining(), BigDecimal::add);
			if (batch.isAvailable(today)) {
				availableByProduct.merge(batch.getProductId(), batch.getQuantityRemaining(), BigDecimal::add);
			}
		}

		List<InventoryOverview.ProductRow> productRows = products.stream()
			.map(product -> {
				BigDecimal available = availableByProduct.getOrDefault(product.getId(), Quantity.ZERO);
				BigDecimal totalRemaining = remainingByProduct.getOrDefault(product.getId(), Quantity.ZERO);
				return new InventoryOverview.ProductRow(product.getId(), product.getName(), product.getUnit(),
						product.getCriticalLevel(), product.getStockVersion(), available, totalRemaining,
						product.isCriticalAt(available));
			})
			.toList();

		List<InventoryOverview.BatchRow> batchRows = batches.stream()
			.map(batch -> {
				Product product = productById.get(batch.getProductId());
				return new InventoryOverview.BatchRow(batch.getId(), batch.getProductId(),
						product != null ? product.getName() : "", product != null ? product.getUnit() : "",
						batch.getPurchaseOrderLineId(), batch.getQuantityReceived(), batch.getQuantityRemaining(),
						batch.getExpiryDate(), batch.getReceivedAt(), batch.isExpired(today),
						batch.isAvailable(today));
			})
			.toList();

		List<InventoryOverview.MovementRow> movementRows = stockMovementRepository
			.findAllByOrderByOccurredAtDescIdDesc()
			.stream()
			.map(movement -> {
				Product product = productById.get(movement.getProductId());
				return new InventoryOverview.MovementRow(movement.getId(), movement.getBatchId(),
						movement.getProductId(), product != null ? product.getName() : "", movement.getKind().name(),
						movement.getQuantityDelta(), movement.getOccurredAt(), movement.getCauseId());
			})
			.toList();

		List<InventoryOverview.CountRow> countRows = inventoryCountRepository.findAllByOrderByCreatedAtDescIdDesc()
			.stream()
			.map(count -> new InventoryOverview.CountRow(count.getId(), count.getStatus().name(),
					count.getCreatedAt(), count.getCompletedAt(), count.getLines()
						.stream()
						.map(line -> {
							StockBatch batch = batchById.get(line.getBatchId());
							Product product = batch != null ? productById.get(batch.getProductId()) : null;
							return new InventoryOverview.CountLineRow(line.getId(), line.getBatchId(),
									product != null ? product.getName() : "", line.getSnapshotQty(),
									line.getCountedQty(), line.getStockVersion(), line.adjustmentDelta());
						})
						.toList()))
			.toList();

		List<InventoryOverview.AlertRow> alertRows = stockAlertRepository.findAllByOrderByOpenedAtDescIdDesc()
			.stream()
			.map(alert -> {
				Product product = productById.get(alert.getProductId());
				BigDecimal available = availableByProduct.getOrDefault(alert.getProductId(), Quantity.ZERO);
				return new InventoryOverview.AlertRow(alert.getId(), alert.getProductId(),
						product != null ? product.getName() : "", product != null ? product.getUnit() : "",
						alert.getStatus().name(), alert.getOpenedAt(), alert.getClosedAt(),
						alert.getDecision() != null ? alert.getDecision().name() : null, alert.getDecisionComment(),
						available, product != null ? product.getCriticalLevel() : Quantity.ZERO);
			})
			.toList();

		return new InventoryOverview(today, productRows, batchRows, movementRows, countRows, alertRows);
	}

	private Product lockProduct(UUID productId) {
		return productRepository.lockById(productId)
			.orElseThrow(() -> new BusinessRuleException("Продукт не найден"));
	}

	/**
	 * Recomputes available stock of the product (its row is already locked) and opens or
	 * closes low-stock alerts according to the domain policy.
	 */
	private void refreshAlert(Product product, Instant now) {
		LocalDate today = calendar.today();
		BigDecimal available = stockBatchRepository.lockByProductId(product.getId())
			.stream()
			.filter(batch -> batch.isAvailable(today))
			.map(StockBatch::getQuantityRemaining)
			.reduce(Quantity.ZERO, BigDecimal::add);
		List<StockAlert> alerts = stockAlertRepository.findByProductId(product.getId());
		List<StockAlert> changed = StockAlertPolicy.evaluate(product, available, alerts, now);
		if (!changed.isEmpty()) {
			stockAlertRepository.saveAll(changed);
		}
	}

}
