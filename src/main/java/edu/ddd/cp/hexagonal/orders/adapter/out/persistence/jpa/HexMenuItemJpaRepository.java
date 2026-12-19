package edu.ddd.cp.hexagonal.orders.adapter.out.persistence.jpa;

import java.util.List;
import java.util.UUID;

import edu.ddd.cp.hexagonal.orders.adapter.out.persistence.entity.HexMenuItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HexMenuItemJpaRepository extends JpaRepository<HexMenuItemEntity, UUID> {

	List<HexMenuItemEntity> findAllByOrderByNameAsc();

}
