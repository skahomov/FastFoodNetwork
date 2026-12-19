package edu.ddd.cp.hexagonal.purchasing.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.domain.PurchasingProduct;

public interface PurchasingProductRepository {

	Optional<PurchasingProduct> findById(UUID id);

	List<PurchasingProduct> findAllOrderedByName();

}
