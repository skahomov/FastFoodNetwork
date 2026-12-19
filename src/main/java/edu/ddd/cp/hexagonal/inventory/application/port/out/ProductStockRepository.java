package edu.ddd.cp.hexagonal.inventory.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.domain.ProductStock;

public interface ProductStockRepository {

	Optional<ProductStock> findById(UUID id);

	Optional<ProductStock> findByIdForUpdate(UUID id);

	List<ProductStock> lockAllOrdered();

	List<ProductStock> findAllOrdered();

	ProductStock save(ProductStock product);

}
