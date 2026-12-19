package edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.jpa.HexSupplierJpaRepository;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.SupplierRepository;
import edu.ddd.cp.hexagonal.purchasing.domain.Supplier;

import org.springframework.stereotype.Repository;

@Repository("hexSupplierPersistenceAdapter")
public class SupplierPersistenceAdapter implements SupplierRepository {

	private final HexSupplierJpaRepository repository;

	public SupplierPersistenceAdapter(HexSupplierJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Optional<Supplier> findById(UUID id) {
		return repository.findById(id).map(PurchasingPersistenceMapper::toDomain);
	}

	@Override
	public Optional<Supplier> findFirstOrderedByName() {
		return repository.findFirstByOrderByNameAsc().map(PurchasingPersistenceMapper::toDomain);
	}

	@Override
	public List<Supplier> findAllOrderedByName() {
		return repository.findAllByOrderByNameAsc()
			.stream()
			.map(PurchasingPersistenceMapper::toDomain)
			.toList();
	}

}
