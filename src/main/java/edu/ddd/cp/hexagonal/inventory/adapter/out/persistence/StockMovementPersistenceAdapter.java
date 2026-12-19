package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence;

import java.util.List;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa.HexStockMovementJpaRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.StockMovementRepository;
import edu.ddd.cp.hexagonal.inventory.domain.StockMovement;

import org.springframework.stereotype.Repository;

@Repository
public class StockMovementPersistenceAdapter implements StockMovementRepository {

	private final HexStockMovementJpaRepository repository;

	public StockMovementPersistenceAdapter(HexStockMovementJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public StockMovement save(StockMovement movement) {
		return InventoryPersistenceMapper
			.toDomain(repository.save(InventoryPersistenceMapper.toEntity(movement)));
	}

	@Override
	public List<StockMovement> findAllRecentFirst() {
		return repository.findAllByOrderByOccurredAtDescIdDesc()
			.stream()
			.map(InventoryPersistenceMapper::toDomain)
			.toList();
	}

}
