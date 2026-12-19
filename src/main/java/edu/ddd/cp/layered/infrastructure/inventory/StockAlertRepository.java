package edu.ddd.cp.layered.infrastructure.inventory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.layered.domain.inventory.StockAlert;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockAlertRepository extends JpaRepository<StockAlert, UUID> {

	List<StockAlert> findByProductId(UUID productId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from LayeredStockAlert a where a.id = :id")
	Optional<StockAlert> lockById(@Param("id") UUID id);

	List<StockAlert> findAllByOrderByOpenedAtDescIdDesc();

}
