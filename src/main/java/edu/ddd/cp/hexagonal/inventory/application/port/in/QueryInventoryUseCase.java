package edu.ddd.cp.hexagonal.inventory.application.port.in;

import edu.ddd.cp.hexagonal.inventory.application.query.InventoryOverview;

public interface QueryInventoryUseCase {

	InventoryOverview getOverview();

}
