package edu.ddd.cp.shared.analytics;

public record OutboxStatus(long pendingEvents, String lastError) {
}
