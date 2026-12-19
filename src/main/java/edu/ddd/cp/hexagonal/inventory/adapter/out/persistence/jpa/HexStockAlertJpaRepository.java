package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexStockAlertEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HexStockAlertJpaRepository extends JpaRepository<HexStockAlertEntity, UUID> {

	List<HexStockAlertEntity> findByProductId(UUID productId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from HexStockAlert a where a.id = :id")
	Optional<HexStockAlertEntity> lockById(@Param("id") UUID id);

	List<HexStockAlertEntity> findAllByOrderByOpenedAtDescIdDesc();

}
