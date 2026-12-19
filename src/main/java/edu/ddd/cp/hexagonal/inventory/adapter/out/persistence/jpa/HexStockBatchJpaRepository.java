package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexStockBatchEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HexStockBatchJpaRepository extends JpaRepository<HexStockBatchEntity, UUID> {

	Optional<HexStockBatchEntity> findByPurchaseOrderLineId(UUID purchaseOrderLineId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select b from HexStockBatch b
			where b.productId = :productId
			order by b.expiryDate, b.receivedAt, b.id
			""")
	List<HexStockBatchEntity> lockByProductId(@Param("productId") UUID productId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("""
			select b from HexStockBatch b
			where b.expiryDate < :today and b.quantityRemaining > 0
			order by b.productId, b.expiryDate, b.receivedAt, b.id
			""")
	List<HexStockBatchEntity> lockExpired(@Param("today") LocalDate today);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select b from HexStockBatch b where b.id = :id")
	Optional<HexStockBatchEntity> lockById(@Param("id") UUID id);

	List<HexStockBatchEntity> findAllByOrderByExpiryDateAscReceivedAtAscIdAsc();

}
