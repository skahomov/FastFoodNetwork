package edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity.HexPurchaseOrderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HexPurchaseOrderJpaRepository extends JpaRepository<HexPurchaseOrderEntity, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from HexPurchaseOrder o where o.id = :id")
	Optional<HexPurchaseOrderEntity> lockById(@Param("id") UUID id);

	@EntityGraph(attributePaths = "lines")
	List<HexPurchaseOrderEntity> findAllByOrderByCreatedAtDescIdDesc();

}
