package edu.ddd.cp.layered.infrastructure.orders;

import java.util.List;
import java.util.UUID;

import edu.ddd.cp.layered.domain.orders.MenuItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuItemRepository extends JpaRepository<MenuItem, UUID> {

	List<MenuItem> findAllByOrderByNameAsc();

}
