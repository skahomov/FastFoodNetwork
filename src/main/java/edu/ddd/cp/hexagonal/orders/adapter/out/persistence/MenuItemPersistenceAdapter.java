package edu.ddd.cp.hexagonal.orders.adapter.out.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.orders.adapter.out.persistence.jpa.HexMenuItemJpaRepository;
import edu.ddd.cp.hexagonal.orders.application.port.out.MenuItemRepository;
import edu.ddd.cp.hexagonal.orders.domain.MenuItem;

import org.springframework.stereotype.Repository;

@Repository("hexMenuItemPersistenceAdapter")
public class MenuItemPersistenceAdapter implements MenuItemRepository {

	private final HexMenuItemJpaRepository repository;

	public MenuItemPersistenceAdapter(HexMenuItemJpaRepository repository) {
		this.repository = repository;
	}

	@Override
	public Optional<MenuItem> findById(UUID id) {
		return repository.findById(id).map(OrdersPersistenceMapper::toDomain);
	}

	@Override
	public List<MenuItem> findAll() {
		return repository.findAllByOrderByNameAsc()
			.stream()
			.map(OrdersPersistenceMapper::toDomain)
			.toList();
	}

}
