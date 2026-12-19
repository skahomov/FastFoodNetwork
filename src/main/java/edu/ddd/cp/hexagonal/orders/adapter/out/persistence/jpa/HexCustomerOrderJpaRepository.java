package edu.ddd.cp.hexagonal.orders.adapter.out.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.orders.adapter.out.persistence.entity.HexCustomerOrderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HexCustomerOrderJpaRepository extends JpaRepository<HexCustomerOrderEntity, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from HexCustomerOrder o where o.id = :id")
	Optional<HexCustomerOrderEntity> lockById(@Param("id") UUID id);

	@EntityGraph(attributePaths = "lines")
	List<HexCustomerOrderEntity> findAllByOrderByCreatedAtDescIdDesc();

}
