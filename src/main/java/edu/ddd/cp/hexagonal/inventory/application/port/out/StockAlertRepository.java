package edu.ddd.cp.hexagonal.inventory.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.domain.StockAlert;

public interface StockAlertRepository {

	List<StockAlert> findByProductId(UUID productId);

	Optional<StockAlert> findByIdForUpdate(UUID id);

	List<StockAlert> findAllNewestFirst();

	StockAlert save(StockAlert alert);

	List<StockAlert> saveAll(List<StockAlert> alerts);

}
