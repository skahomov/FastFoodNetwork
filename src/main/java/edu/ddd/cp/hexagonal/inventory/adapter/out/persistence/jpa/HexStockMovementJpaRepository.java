package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa;

import java.util.List;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexStockMovementEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HexStockMovementJpaRepository extends JpaRepository<HexStockMovementEntity, UUID> {

	List<HexStockMovementEntity> findAllByOrderByOccurredAtDescIdDesc();

}
