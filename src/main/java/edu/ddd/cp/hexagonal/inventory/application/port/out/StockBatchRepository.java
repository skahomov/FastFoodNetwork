package edu.ddd.cp.hexagonal.inventory.application.port.out;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.domain.StockBatch;

public interface StockBatchRepository {

	Optional<StockBatch> findByPurchaseOrderLineId(UUID purchaseOrderLineId);

	List<StockBatch> lockByProductId(UUID productId);

	List<StockBatch> lockExpired(LocalDate today);

	Optional<StockBatch> lockById(UUID id);

	List<StockBatch> findAllOrdered();

	StockBatch save(StockBatch batch);

	List<StockBatch> saveAll(List<StockBatch> batches);

}
