package edu.ddd.cp.hexagonal.inventory.application.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import edu.ddd.cp.hexagonal.inventory.application.port.in.WriteOffExpiredUseCase;
import edu.ddd.cp.hexagonal.inventory.application.port.out.ProductStockRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.RestaurantCalendarPort;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockBatchRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockMovementRepository;
import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;
import edu.ddd.cp.hexagonal.inventory.domain.StockBatch;
import edu.ddd.cp.hexagonal.inventory.domain.StockMovement;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WriteOffExpiredStockService implements WriteOffExpiredUseCase {

	private final ProductStockRepository productRepository;

	private final StockBatchRepository stockBatchRepository;

	private final StockMovementRepository stockMovementRepository;

	private final RestaurantCalendarPort calendar;

	private final LowStockAlertCoordinator alertCoordinator;

	public WriteOffExpiredStockService(ProductStockRepository productRepository,
			StockBatchRepository stockBatchRepository, StockMovementRepository stockMovementRepository,
			RestaurantCalendarPort calendar, LowStockAlertCoordinator alertCoordinator) {
		this.productRepository = productRepository;
		this.stockBatchRepository = stockBatchRepository;
		this.stockMovementRepository = stockMovementRepository;
		this.calendar = calendar;
		this.alertCoordinator = alertCoordinator;
	}

	@Override
	@Transactional
	public int writeOffExpired() {
		LocalDate today = calendar.today();
		Instant now = calendar.now();
		List<ProductStock> products = productRepository.lockAllOrdered();
		Map<UUID, ProductStock> productById = products.stream()
			.collect(Collectors.toMap(ProductStock::id, Function.identity()));
		List<StockBatch> expired = stockBatchRepository.lockExpired(today);

		Map<UUID, List<StockBatch>> byProduct = expired.stream()
			.collect(Collectors.groupingBy(StockBatch::productId, LinkedHashMap::new, Collectors.toList()));
		int writtenOff = 0;
		for (Map.Entry<UUID, List<StockBatch>> entry : byProduct.entrySet()) {
			ProductStock product = productById.get(entry.getKey());
			if (product == null) {
				continue;
			}
			boolean changed = false;
			for (StockBatch batch : entry.getValue()) {
				Optional<BigDecimal> delta = batch.writeOffExpired(today);
				if (delta.isPresent()) {
					changed = true;
					writtenOff++;
					stockMovementRepository.save(StockMovement.expiryWriteOff(UUID.randomUUID(), batch.id(),
							batch.productId(), delta.get(), now));
				}
			}
			if (changed) {
				stockBatchRepository.saveAll(entry.getValue());
				product.registerStockChange();
				productRepository.save(product);
				alertCoordinator.refresh(product, now);
			}
		}
		return writtenOff;
	}

}
