package edu.ddd.cp.layered.application.inventory;

import java.util.UUID;

import edu.ddd.cp.layered.domain.inventory.AlertDecision;

public record DecideStockAlertCommand(UUID alertId, AlertDecision decision, String comment) {
}
