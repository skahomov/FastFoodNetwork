package edu.ddd.cp.hexagonal.purchasing.application.port.in;

import edu.ddd.cp.hexagonal.purchasing.application.query.PurchasingOverview;

public interface QueryPurchasingUseCase {

	PurchasingOverview getOverview();

}
