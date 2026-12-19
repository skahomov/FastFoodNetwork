package edu.ddd.cp.hexagonal.inventory.application.port.out;

import java.util.List;

import edu.ddd.cp.hexagonal.inventory.domain.StockMovement;

public interface StockMovementRepository {

	StockMovement save(StockMovement movement);

	List<StockMovement> findAllRecentFirst();

}
