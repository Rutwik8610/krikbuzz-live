package com.krikbuzz.backend.exception;

/**
 * Exception thrown when a requested match cannot be found.
 */
public class MatchNotFoundException extends RuntimeException {

	public MatchNotFoundException(String message) {
		super(message);
	}
}
