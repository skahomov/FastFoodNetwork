package edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.jpa.HexPurchasingProductJpaRepository;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchasingProductRepository;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchasingProduct;

import org.springframework.stereotype.Repository;

@Repository("hexPurchasingProductPersistenceAdapter")
public class PurchasingProductPersistenceAdapter implements PurchasingProductRepository {

	private final HexPurchasingProductJpaRepository repository;

	public PurchasingProductPersistenceAdapter(HexPurchasingProductJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Optional<PurchasingProduct> findById(UUID id) {
		return repository.findById(id).map(PurchasingPersistenceMapper::toDomain);
	}

	@Override
	public List<PurchasingProduct> findAllOrderedByName() {
		return repository.findAllByOrderByNameAsc()
			.stream()
			.map(PurchasingPersistenceMapper::toDomain)
			.toList();
	}

}
