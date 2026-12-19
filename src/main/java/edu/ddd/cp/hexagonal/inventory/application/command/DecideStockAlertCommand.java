package edu.ddd.cp.hexagonal.inventory.application.command;

import java.util.UUID;

import edu.ddd.cp.hexagonal.inventory.domain.AlertDecision;

public record DecideStockAlertCommand(UUID alertId, AlertDecision decision, String comment) {
}
