package edu.ddd.cp.layered.infrastructure.purchasing;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.layered.domain.purchasing.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierRepository extends JpaRepository<Supplier, UUID> {

	List<Supplier> findAllByOrderByNameAsc();

	Optional<Supplier> findFirstByOrderByNameAsc();

}
