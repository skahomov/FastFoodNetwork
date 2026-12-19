package edu.ddd.cp.hexagonal.inventory.application.port.in;

import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.application.command.ApplyInventoryCountCommand;

public interface ManageInventoryCountUseCase {

	UUID startCount();

	void applyCount(ApplyInventoryCountCommand command);

}
