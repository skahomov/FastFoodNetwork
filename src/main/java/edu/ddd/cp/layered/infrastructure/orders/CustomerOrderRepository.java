package edu.ddd.cp.layered.infrastructure.orders;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.layered.domain.orders.CustomerOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, UUID> {

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select o from LayeredCustomerOrder o where o.id = :id")
	Optional<CustomerOrder> lockById(@Param("id") UUID id);

	@EntityGraph(attributePaths = "lines")
	List<CustomerOrder> findAllByOrderByCreatedAtDescIdDesc();

}
