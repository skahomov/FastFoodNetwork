package edu.ddd.cp.layered.infrastructure.purchasing;

import java.util.List;
import java.util.UUID;

import edu.ddd.cp.layered.domain.purchasing.PurchasingProduct;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PurchasingProductRepository extends JpaRepository<PurchasingProduct, UUID> {

	List<PurchasingProduct> findAllByOrderByNameAsc();

}
