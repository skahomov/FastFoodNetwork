package edu.ddd.cp.hexagonal.orders.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.orders.domain.MenuItem;

public interface MenuItemRepository {

	Optional<MenuItem> findById(UUID id);

	List<MenuItem> findAll();

}
