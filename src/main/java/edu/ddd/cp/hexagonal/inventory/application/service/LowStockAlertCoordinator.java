package edu.ddd.cp.hexagonal.inventory.application.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import edu.ddd.cp.hexagonal.inventory.application.port.out.RestaurantCalendarPort;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockAlertRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockBatchRepository;
import edu.ddd.cp.hexagonal.inventory.domain.LowStockMonitor;
import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;
import edu.ddd.cp.hexagonal.inventory.domain.StockAlert;
import edu.ddd.cp.hexagonal.inventory.domain.StockBatch;
import edu.ddd.cp.shared.kernel.Quantity;

import org.springframework.stereotype.Component;

/**
 * Application helper shared by stock-changing use cases: recomputes available stock
 * of a product (whose row is already locked) and persists alert transitions returned
 * by the domain policy.
 */
@Component
public class LowStockAlertCoordinator {

	private final StockBatchRepository stockBatchRepository;

	private final StockAlertRepository stockAlertRepository;

	private final RestaurantCalendarPort calendar;

	public LowStockAlertCoordinator(StockBatchRepository stockBatchRepository,
			StockAlertRepository stockAlertRepository, RestaurantCalendarPort calendar) {
		this.stockBatchRepository = stockBatchRepository;
		this.stockAlertRepository = stockAlertRepository;
		this.calendar = calendar;
	}

	public void refresh(ProductStock product, Instant now) {
		LocalDate today = calendar.today();
		BigDecimal available = stockBatchRepository.lockByProductId(product.id())
			.stream()
			.filter(batch -> batch.isAvailable(today))
			.map(StockBatch::quantityRemaining)
			.reduce(Quantity.ZERO, BigDecimal::add);
		List<StockAlert> existing = stockAlertRepository.findByProductId(product.id());
		List<StockAlert> changed = LowStockMonitor.evaluate(product, available, existing, now);
		if (!changed.isEmpty()) {
			stockAlertRepository.saveAll(changed);
		}
	}

}
