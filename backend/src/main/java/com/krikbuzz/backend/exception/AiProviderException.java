package com.krikbuzz.backend.exception;

/**
 * Exception thrown when the configured AI provider is unavailable, misconfigured,
 * times out, or returns an error.
 */
public class AiProviderException extends RuntimeException {

	public AiProviderException(String message) {
		super(message);
	}

	public AiProviderException(String message, Throwable cause) {
		super(message, cause);
	}
}
