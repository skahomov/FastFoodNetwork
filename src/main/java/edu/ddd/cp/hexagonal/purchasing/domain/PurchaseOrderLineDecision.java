package edu.ddd.cp.hexagonal.purchasing.domain;

import java.time.LocalDate;
import java.util.UUID;

import edu.ddd.cp.shared.kernel.BusinessRuleException;

/**
 * Manager's inspection decision for a single purchase order line. An accepted line
 * must provide an expiry date; a rejected line is returned to the supplier.
 */
public record PurchaseOrderLineDecision(UUID lineId, boolean accepted, LocalDate expiryDate, String rejectionReason) {

	public PurchaseOrderLineDecision {
		if (lineId == null) {
			throw new BusinessRuleException("Не выбрана строка поставки");
		}
		if (accepted && expiryDate == null) {
			throw new BusinessRuleException("Укажите срок годности для принятой строки");
		}
		rejectionReason = normalizeReason(rejectionReason);
	}

	private static String normalizeReason(String reason) {
		if (reason == null) {
			return null;
		}
		String trimmed = reason.trim();
		return trimmed.isEmpty() ? null : trimmed;
	}

}
