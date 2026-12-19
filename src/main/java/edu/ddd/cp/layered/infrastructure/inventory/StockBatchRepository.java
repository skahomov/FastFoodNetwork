package edu.ddd.cp.layered.infrastructure.inventory;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.layered.domain.inventory.StockBatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockBatchRepository extends JpaRepository<StockBatch, UUID> {

	Optional<StockBatch> findByPurchaseOrderLineId(UUID purchaseOrderLineId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select b from LayeredStockBatch b
			where b.productId = :productId
			order by b.expiryDate, b.receivedAt, b.id
			""")
	List<StockBatch> lockByProductId(@Param("productId") UUID productId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select b from LayeredStockBatch b
			where b.expiryDate < :today and b.quantityRemaining > 0
			order by b.productId, b.expiryDate, b.receivedAt, b.id
			""")
	List<StockBatch> lockExpired(@Param("today") LocalDate today);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select b from LayeredStockBatch b where b.id = :id")
	Optional<StockBatch> lockById(@Param("id") UUID id);

	List<StockBatch> findAllByOrderByExpiryDateAscReceivedAtAscIdAsc();

}
