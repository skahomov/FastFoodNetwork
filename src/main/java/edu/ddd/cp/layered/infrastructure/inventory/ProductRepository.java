package edu.ddd.cp.layered.infrastructure.inventory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.layered.domain.inventory.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from LayeredProduct p where p.id = :id")
	Optional<Product> lockById(@Param("id") UUID id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from LayeredProduct p order by p.id")
	List<Product> lockAllOrdered();

	List<Product> findAllByOrderByNameAsc();

}
