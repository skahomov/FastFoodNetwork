package edu.ddd.cp.shared.kernel;

/**
 * Violation of a domain/business rule. Controllers translate it into a user-facing
 * error message; transactions roll back unless a specific subclass says otherwise.
 */
public class BusinessRuleException extends RuntimeException {

	public BusinessRuleException(String message) {
		super(message);
	}

}
