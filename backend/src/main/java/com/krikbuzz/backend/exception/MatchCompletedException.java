package com.krikbuzz.backend.exception;

/**
 * Exception thrown when attempting to record deliveries for a completed match.
 */
public class MatchCompletedException extends RuntimeException {

	public MatchCompletedException(String message) {
		super(message);
	}
}
