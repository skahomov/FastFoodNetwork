package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexProductEntity;
import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa.HexProductJpaRepository;
import edu.ddd.cp.hexagonal.inventory.application.port.out.ProductStockRepository;
import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;

import org.springframework.stereotype.Repository;

@Repository
public class ProductStockPersistenceAdapter implements ProductStockRepository {

	private final HexProductJpaRepository repository;

	public ProductStockPersistenceAdapter(HexProductJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Optional<ProductStock> findById(UUID id) {
		return repository.findById(id).map(InventoryPersistenceMapper::toDomain);
	}

	@Override
	public Optional<ProductStock> findByIdForUpdate(UUID id) {
		return repository.lockById(id).map(InventoryPersistenceMapper::toDomain);
	}

	@Override
	public List<ProductStock> lockAllOrdered() {
		return repository.lockAllOrdered().stream().map(InventoryPersistenceMapper::toDomain).toList();
	}

	@Override
	public List<ProductStock> findAllOrdered() {
		return repository.findAllByOrderByNameAsc().stream().map(InventoryPersistenceMapper::toDomain).toList();
	}

	@Override
	public ProductStock save(ProductStock product) {
		HexProductEntity saved = repository.save(InventoryPersistenceMapper.toEntity(product));
		return InventoryPersistenceMapper.toDomain(saved);
	}

}
