package edu.ddd.cp.layered.infrastructure.inventory;

import java.util.List;
import java.util.UUID;

import edu.ddd.cp.layered.domain.inventory.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockMovementRepository extends JpaRepository<StockMovement, UUID> {

	List<StockMovement> findAllByOrderByOccurredAtDescIdDesc();

}
