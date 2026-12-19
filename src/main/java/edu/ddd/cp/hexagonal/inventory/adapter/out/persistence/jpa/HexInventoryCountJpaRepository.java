package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexInventoryCountEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HexInventoryCountJpaRepository extends JpaRepository<HexInventoryCountEntity, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from HexInventoryCount c where c.id = :id")
	Optional<HexInventoryCountEntity> lockById(@Param("id") UUID id);

	List<HexInventoryCountEntity> findAllByOrderByCreatedAtDescIdDesc();

}
