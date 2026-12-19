package edu.ddd.cp.hexagonal.inventory.application.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.application.command.ReceiveStockCommand;
import edu.ddd.cp.hexagonal.inventory.application.port.in.ReceiveStockUseCase;
import edu.ddd.cp.hexagonal.inventory.application.port.out.ProductStockRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.RestaurantCalendarPort;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockBatchRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockMovementRepository;
import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;
import edu.ddd.cp.hexagonal.inventory.domain.StockBatch;
import edu.ddd.cp.hexagonal.inventory.domain.StockMovement;
import edu.ddd.cp.shared.kernel.BusinessRuleException;
import edu.ddd.cp.shared.kernel.Quantity;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReceiveStockService implements ReceiveStockUseCase {

	private final ProductStockRepository productRepository;

	private final StockBatchRepository stockBatchRepository;

	private final StockMovementRepository stockMovementRepository;

	private final RestaurantCalendarPort calendar;

	private final LowStockAlertCoordinator alertCoordinator;

	public ReceiveStockService(ProductStockRepository productRepository, StockBatchRepository stockBatchRepository,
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
	public UUID receive(ReceiveStockCommand command) {
		if (command.productId() == null) {
			throw new BusinessRuleException("Не выбран продукт");
		}
		BigDecimal quantity = Quantity.requirePositive(command.quantity(),
				"Количество поступления должно быть положительным");
		if (command.expiryDate() == null) {
			throw new BusinessRuleException("Укажите срок годности партии");
		}
		ProductStock product = productRepository.findByIdForUpdate(command.productId())
			.orElseThrow(() -> new BusinessRuleException("Продукт не найден"));

		if (command.purchaseOrderLineId() != null) {
			Optional<StockBatch> existing = stockBatchRepository
				.findByPurchaseOrderLineId(command.purchaseOrderLineId());
			if (existing.isPresent()) {
				if (!existing.get().productId().equals(product.id())) {
					throw new BusinessRuleException("Строка поставки относится к другому продукту");
				}
				if (!existing.get().expiryDate().equals(command.expiryDate())) {
					throw new BusinessRuleException("Строка поставки уже принята с другим сроком годности");
				}
				return existing.get().id();
			}
		}

		Instant now = calendar.now();
		StockBatch batch = StockBatch.receive(UUID.randomUUID(), product.id(), command.purchaseOrderLineId(),
				quantity, command.expiryDate(), now);
		stockBatchRepository.save(batch);
		stockMovementRepository.save(StockMovement.receipt(UUID.randomUUID(), batch.id(), product.id(), quantity, now));
		product.registerStockChange();
		productRepository.save(product);
		alertCoordinator.refresh(product, now);
		return batch.id();
	}

}
