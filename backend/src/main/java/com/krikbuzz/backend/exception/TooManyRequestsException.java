package com.krikbuzz.backend.exception;

/**
 * Exception thrown when a user exceeds the chat rate limit or sends spam.
 */
public class TooManyRequestsException extends RuntimeException {

	public TooManyRequestsException(String message) {
		super(message);
	}
}
