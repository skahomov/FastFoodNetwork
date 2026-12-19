package edu.ddd.cp.layered.infrastructure.purchasing;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.layered.domain.purchasing.PurchaseOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from LayeredPurchaseOrder o where o.id = :id")
	Optional<PurchaseOrder> lockById(@Param("id") UUID id);

	@EntityGraph(attributePaths = "lines")
	List<PurchaseOrder> findAllByOrderByCreatedAtDescIdDesc();

}
