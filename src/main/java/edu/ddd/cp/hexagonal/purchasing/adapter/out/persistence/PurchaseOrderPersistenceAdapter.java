package edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity.HexPurchaseOrderEntity;
import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.jpa.HexPurchaseOrderJpaRepository;
import edu.ddd.cp.hexagonal.purchasing.application.port.out.PurchaseOrderRepository;
import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrder;

import org.springframework.stereotype.Repository;

@Repository("hexPurchaseOrderPersistenceAdapter")
public class PurchaseOrderPersistenceAdapter implements PurchaseOrderRepository {

	private final HexPurchaseOrderJpaRepository repository;

	public PurchaseOrderPersistenceAdapter(HexPurchaseOrderJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Optional<PurchaseOrder> lockById(UUID id) {
		return repository.lockById(id).map(PurchasingPersistenceMapper::toDomain);
	}

	@Override
	public List<PurchaseOrder> findAllNewestFirst() {
		return repository.findAllByOrderByCreatedAtDescIdDesc()
			.stream()
			.map(PurchasingPersistenceMapper::toDomain)
			.toList();
	}

	@Override
	public PurchaseOrder save(PurchaseOrder order) {
		Optional<HexPurchaseOrderEntity> existing = repository.findById(order.id());
		HexPurchaseOrderEntity entity;
		if (existing.isPresent()) {
			entity = existing.get();
			PurchasingPersistenceMapper.applyToEntity(entity, order);
		}
		else {
			entity = PurchasingPersistenceMapper.toEntity(order);
		}
		return PurchasingPersistenceMapper.toDomain(repository.saveAndFlush(entity));
	}

}
