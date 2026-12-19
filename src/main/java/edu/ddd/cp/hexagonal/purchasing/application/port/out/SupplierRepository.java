package edu.ddd.cp.hexagonal.purchasing.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.domain.Supplier;

public interface SupplierRepository {

	Optional<Supplier> findById(UUID id);

	Optional<Supplier> findFirstOrderedByName();

	List<Supplier> findAllOrderedByName();

}
