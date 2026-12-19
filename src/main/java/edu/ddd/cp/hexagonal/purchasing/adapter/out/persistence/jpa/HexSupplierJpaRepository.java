package edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.jpa;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity.HexSupplierEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HexSupplierJpaRepository extends JpaRepository<HexSupplierEntity, UUID> {

	List<HexSupplierEntity> findAllByOrderByNameAsc();

	Optional<HexSupplierEntity> findFirstByOrderByNameAsc();

}
