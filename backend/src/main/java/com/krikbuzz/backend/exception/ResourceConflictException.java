package com.krikbuzz.backend.exception;

/**
 * Exception thrown when an operation conflicts with the current resource state
 * (e.g., modifying a non-upcoming match or removing the last ADMIN account).
 */
public class ResourceConflictException extends RuntimeException {

	public ResourceConflictException(String message) {
		super(message);
	}
}
