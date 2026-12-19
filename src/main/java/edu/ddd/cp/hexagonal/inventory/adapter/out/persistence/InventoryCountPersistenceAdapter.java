package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa.HexInventoryCountJpaRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.InventoryCountRepository;
import edu.ddd.cp.hexagonal.inventory.domain.InventoryCount;

import org.springframework.stereotype.Repository;

@Repository
public class InventoryCountPersistenceAdapter implements InventoryCountRepository {

	private final HexInventoryCountJpaRepository repository;

	public InventoryCountPersistenceAdapter(HexInventoryCountJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Optional<InventoryCount> lockById(UUID id) {
		return repository.lockById(id).map(InventoryPersistenceMapper::toDomain);
	}

	@Override
	public InventoryCount save(InventoryCount count) {
		return InventoryPersistenceMapper
			.toDomain(repository.save(InventoryPersistenceMapper.toEntity(count)));
	}

	@Override
	public List<InventoryCount> findAllNewestFirst() {
		return repository.findAllByOrderByCreatedAtDescIdDesc()
			.stream()
			.map(InventoryPersistenceMapper::toDomain)
			.toList();
	}

}
