package edu.ddd.cp.hexagonal.inventory.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.domain.InventoryCount;

public interface InventoryCountRepository {

	Optional<InventoryCount> lockById(UUID id);

	InventoryCount save(InventoryCount count);

	List<InventoryCount> findAllNewestFirst();

}
