package edu.ddd.cp.hexagonal.inventory.application.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.application.command.ConsumeStockCommand;
import edu.ddd.cp.hexagonal.inventory.application.port.in.ConsumeStockUseCase;
import edu.ddd.cp.hexagonal.inventory.application.port.out.ProductStockRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.RestaurantCalendarPort;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockBatchRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockMovementRepository;
import edu.ddd.cp.hexagonal.inventory.domain.FefoAllocator;
import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;
import edu.ddd.cp.hexagonal.inventory.domain.StockBatch;
import edu.ddd.cp.hexagonal.inventory.domain.StockMovement;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsumeStockService implements ConsumeStockUseCase {

	private final ProductStockRepository productRepository;

	private final StockBatchRepository stockBatchRepository;

	private final StockMovementRepository stockMovementRepository;

	private final RestaurantCalendarPort calendar;

	private final LowStockAlertCoordinator alertCoordinator;

	public ConsumeStockService(ProductStockRepository productRepository, StockBatchRepository stockBatchRepository,
			StockMovementRepository stockMovementRepository, RestaurantCalendarPort calendar,
			LowStockAlertCoordinator alertCoordinator) {
		this.productRepository = productRepository;
		this.stockBatchRepository = stockBatchRepository;
		this.stockMovementRepository = stockMovementRepository;
		this.calendar = calendar;
		this.alertCoordinator = alertCoordinator;
	}

	@Override
	@Transactional
	public void consume(ConsumeStockCommand command) {
		if (command.productId() == null) {
			throw new BusinessRuleException("Не выбран продукт");
		}
		BigDecimal quantity = Quantity.requirePositive(command.quantity(), "Количество расхода должно быть положительным");
		ProductStock product = productRepository.findByIdForUpdate(command.productId())
			.orElseThrow(() -> new BusinessRuleException("Продукт не найден"));
		Instant now = calendar.now();
		List<StockBatch> batches = stockBatchRepository.lockByProductId(product.id());
		List<FefoAllocator.Allocation> allocations = FefoAllocator.consume(batches, quantity, calendar.today());

		stockBatchRepository.saveAll(batches);
		for (FefoAllocator.Allocation allocation : allocations) {
			stockMovementRepository.save(StockMovement.consumption(UUID.randomUUID(), allocation.batchId(),
					allocation.productId(), allocation.quantity(), now, command.causeId()));
		}
		product.registerStockChange();
		productRepository.save(product);
		alertCoordinator.refresh(product, now);
	}

}
