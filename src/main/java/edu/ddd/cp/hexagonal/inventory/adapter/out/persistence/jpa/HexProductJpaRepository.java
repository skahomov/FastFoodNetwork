package edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.adapter.out.persistence.entity.HexProductEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HexProductJpaRepository extends JpaRepository<HexProductEntity, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from HexProduct p where p.id = :id")
	Optional<HexProductEntity> lockById(@Param("id") UUID id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from HexProduct p order by p.id")
	List<HexProductEntity> lockAllOrdered();

	List<HexProductEntity> findAllByOrderByNameAsc();

}
