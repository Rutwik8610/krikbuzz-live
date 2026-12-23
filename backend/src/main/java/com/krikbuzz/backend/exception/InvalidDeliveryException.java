package com.krikbuzz.backend.exception;

/**
 * Exception thrown when a delivery payload violates cricket scoring rules.
 */
public class InvalidDeliveryException extends RuntimeException {

	public InvalidDeliveryException(String message) {
		super(message);
	}
}
