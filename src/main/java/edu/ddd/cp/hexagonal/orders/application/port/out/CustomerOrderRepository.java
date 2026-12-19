package edu.ddd.cp.hexagonal.orders.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import edu.ddd.cp.hexagonal.orders.domain.CustomerOrder;

public interface CustomerOrderRepository {

	Optional<CustomerOrder> lockById(UUID id);

	List<CustomerOrder> findAllNewestFirst();

	CustomerOrder save(CustomerOrder order);

}
