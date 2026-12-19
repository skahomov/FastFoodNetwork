package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa.HexStockBatchJpaRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockBatchRepository;
import edu.ddd.cp.hexagonal.inventory.domain.StockBatch;

import org.springframework.stereotype.Repository;

@Repository
public class StockBatchPersistenceAdapter implements StockBatchRepository {

	private final HexStockBatchJpaRepository repository;

	public StockBatchPersistenceAdapter(HexStockBatchJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Optional<StockBatch> findByPurchaseOrderLineId(UUID purchaseOrderLineId) {
		return repository.findByPurchaseOrderLineId(purchaseOrderLineId).map(InventoryPersistenceMapper::toDomain);
	}

	@Override
	public List<StockBatch> lockByProductId(UUID productId) {
		return repository.lockByProductId(productId).stream().map(InventoryPersistenceMapper::toDomain).toList();
	}

	@Override
	public List<StockBatch> lockExpired(LocalDate today) {
		return repository.lockExpired(today).stream().map(InventoryPersistenceMapper::toDomain).toList();
	}

	@Override
	public Optional<StockBatch> lockById(UUID id) {
		return repository.lockById(id).map(InventoryPersistenceMapper::toDomain);
	}

	@Override
	public List<StockBatch> findAllOrdered() {
		return repository.findAllByOrderByExpiryDateAscReceivedAtAscIdAsc()
			.stream()
			.map(InventoryPersistenceMapper::toDomain)
			.toList();
	}

	@Override
	public StockBatch save(StockBatch batch) {
		return InventoryPersistenceMapper
			.toDomain(repository.save(InventoryPersistenceMapper.toEntity(batch)));
	}

	@Override
	public List<StockBatch> saveAll(List<StockBatch> batches) {
		return batches.stream().map(this::save).toList();
	}

}
