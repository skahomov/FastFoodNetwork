package edu.ddd.cp.hexagonal.purchasing.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.purchasing.domain.PurchaseOrder;

public interface PurchaseOrderRepository {

	Optional<PurchaseOrder> lockById(UUID id);

	List<PurchaseOrder> findAllNewestFirst();

	PurchaseOrder save(PurchaseOrder order);

}
