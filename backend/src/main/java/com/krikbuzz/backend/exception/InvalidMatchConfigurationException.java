package com.krikbuzz.backend.exception;

/**
 * Exception thrown when a match configuration violates domain rules.
 */
public class InvalidMatchConfigurationException extends RuntimeException {

	public InvalidMatchConfigurationException(String message) {
		super(message);
	}
}
