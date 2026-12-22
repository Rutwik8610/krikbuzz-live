package com.krikbuzz.backend.exception;

/**
 * Exception thrown when attempting to register an email that already exists.
 */
public class DuplicateEmailException extends RuntimeException {

	public DuplicateEmailException(String message) {
		super(message);
	}
}
