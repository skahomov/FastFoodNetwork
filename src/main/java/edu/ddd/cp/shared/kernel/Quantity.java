package edu.ddd.cp.shared.kernel;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Helpers for stock quantities stored as numeric(12,3). Quantities are exact
 * decimals with at most three fractional digits; binary floating point is never used.
 */
public final class Quantity {

	public static final int SCALE = 3;
	public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);

	private Quantity() {
	}

	public static BigDecimal normalize(BigDecimal value) {
		if (value == null) {
			throw new BusinessRuleException("Количество не задано");
		}
		BigDecimal stripped = value.stripTrailingZeros();
		if (stripped.scale() > SCALE) {
			throw new BusinessRuleException("Количество должно содержать не более трёх знаков после запятой");
		}
		return value.setScale(SCALE, RoundingMode.UNNECESSARY);
	}

	public static BigDecimal requirePositive(BigDecimal value, String message) {
		BigDecimal normalized = normalize(value);
		if (normalized.signum() <= 0) {
			throw new BusinessRuleException(message);
		}
		return normalized;
	}

	public static BigDecimal requireNonNegative(BigDecimal value, String message) {
		BigDecimal normalized = normalize(value);
		if (normalized.signum() < 0) {
			throw new BusinessRuleException(message);
		}
		return normalized;
	}

}
