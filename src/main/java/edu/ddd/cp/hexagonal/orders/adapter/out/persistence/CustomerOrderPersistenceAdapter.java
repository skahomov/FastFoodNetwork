package edu.ddd.cp.hexagonal.orders.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.orders.adapter.out.persistence.entity.HexCustomerOrderEntity;
import edu.ddd.cp.hexagonal.orders.adapter.out.persistence.jpa.HexCustomerOrderJpaRepository;
import edu.ddd.cp.hexagonal.orders.application.port.out.CustomerOrderRepository;
import edu.ddd.cp.hexagonal.orders.domain.CustomerOrder;

import org.springframework.stereotype.Repository;

@Repository("hexCustomerOrderPersistenceAdapter")
public class CustomerOrderPersistenceAdapter implements CustomerOrderRepository {

	private final HexCustomerOrderJpaRepository repository;

	public CustomerOrderPersistenceAdapter(HexCustomerOrderJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Optional<CustomerOrder> lockById(UUID id) {
		return repository.lockById(id).map(OrdersPersistenceMapper::toDomain);
	}

	@Override
	public List<CustomerOrder> findAllNewestFirst() {
		return repository.findAllByOrderByCreatedAtDescIdDesc()
			.stream()
			.map(OrdersPersistenceMapper::toDomain)
			.toList();
	}

	@Override
	public CustomerOrder save(CustomerOrder order) {
		Optional<HexCustomerOrderEntity> existing = repository.findById(order.id());
		HexCustomerOrderEntity entity;
		if (existing.isPresent()) {
			entity = existing.get();
			OrdersPersistenceMapper.applyToEntity(entity, order);
		}
		else {
			entity = OrdersPersistenceMapper.toEntity(order);
		}
		return OrdersPersistenceMapper.toDomain(repository.saveAndFlush(entity));
	}

}
