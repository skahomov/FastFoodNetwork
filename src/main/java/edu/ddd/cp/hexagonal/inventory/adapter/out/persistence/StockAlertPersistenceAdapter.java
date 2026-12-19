package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa.HexStockAlertJpaRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockAlertRepository;
import edu.ddd.cp.hexagonal.inventory.domain.StockAlert;

import org.springframework.stereotype.Repository;

@Repository
public class StockAlertPersistenceAdapter implements StockAlertRepository {

	private final HexStockAlertJpaRepository repository;

	public StockAlertPersistenceAdapter(HexStockAlertJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public List<StockAlert> findByProductId(UUID productId) {
		return repository.findByProductId(productId).stream().map(InventoryPersistenceMapper::toDomain).toList();
	}

	@Override
	public Optional<StockAlert> findByIdForUpdate(UUID id) {
		return repository.lockById(id).map(InventoryPersistenceMapper::toDomain);
	}

	@Override
	public List<StockAlert> findAllNewestFirst() {
		return repository.findAllByOrderByOpenedAtDescIdDesc()
			.stream()
			.map(InventoryPersistenceMapper::toDomain)
			.toList();
	}

	@Override
	public StockAlert save(StockAlert alert) {
		return InventoryPersistenceMapper
			.toDomain(repository.save(InventoryPersistenceMapper.toEntity(alert)));
	}

	@Override
	public List<StockAlert> saveAll(List<StockAlert> alerts) {
		return alerts.stream().map(this::save).toList();
	}

}
