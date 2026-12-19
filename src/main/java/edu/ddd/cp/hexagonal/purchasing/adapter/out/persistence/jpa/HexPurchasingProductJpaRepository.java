package edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.jpa;

import java.util.List;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.adapter.out.persistence.entity.HexPurchasingProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HexPurchasingProductJpaRepository extends JpaRepository<HexPurchasingProductEntity, UUID> {

	List<HexPurchasingProductEntity> findAllByOrderByNameAsc();

}
