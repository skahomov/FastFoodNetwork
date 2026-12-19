package edu.ddd.cp.layered.infrastructure.inventory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.layered.domain.inventory.InventoryCount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryCountRepository extends JpaRepository<InventoryCount, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select c from LayeredInventoryCount c where c.id = :id")
	Optional<InventoryCount> lockById(@Param("id") UUID id);

	List<InventoryCount> findAllByOrderByCreatedAtDescIdDesc();

}
