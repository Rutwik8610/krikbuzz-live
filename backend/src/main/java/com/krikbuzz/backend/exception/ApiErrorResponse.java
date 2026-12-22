package com.krikbuzz.backend.exception;

import java.time.Instant;
import java.util.Map;

/**
 * Standardized error response payload for REST API errors.
 */
public record ApiErrorResponse(
		Instant timestamp,
		int status,
		String error,
		String message,
		Map<String, String> fieldErrors) {
}
