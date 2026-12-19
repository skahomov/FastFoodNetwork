package edu.ddd.cp.hexagonal.orders.application.port.in;

import edu.ddd.cp.hexagonal.orders.application.query.OrdersOverview;

public interface QueryOrdersUseCase {

	OrdersOverview getOverview();

}
