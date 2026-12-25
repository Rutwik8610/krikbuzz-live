package com.krikbuzz.backend.exception;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Global exception handler mapping domain and validation errors to HTTP responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(MatchNotFoundException.class)
	public ResponseEntity<ApiErrorResponse> handleMatchNotFound(MatchNotFoundException ex) {
		return buildErrorResponse(HttpStatus.NOT_FOUND, ex.getMessage(), null);
	}

	@ExceptionHandler(MatchCompletedException.class)
	public ResponseEntity<ApiErrorResponse> handleMatchCompleted(MatchCompletedException ex) {
		return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), null);
	}

	@ExceptionHandler(InvalidDeliveryException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidDelivery(InvalidDeliveryException ex) {
		return buildErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage(), null);
	}

	@ExceptionHandler(InvalidMatchConfigurationException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidMatchConfiguration(
			InvalidMatchConfigurationException ex) {
		return buildErrorResponse(HttpStatus.BAD_REQUEST, ex.getMessage(), null);
	}

	@ExceptionHandler(DuplicateEmailException.class)
	public ResponseEntity<ApiErrorResponse> handleDuplicateEmail(DuplicateEmailException ex) {
		return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), null);
	}

	@ExceptionHandler(ResourceConflictException.class)
	public ResponseEntity<ApiErrorResponse> handleResourceConflict(ResourceConflictException ex) {
		return buildErrorResponse(HttpStatus.CONFLICT, ex.getMessage(), null);
	}

	@ExceptionHandler(TooManyRequestsException.class)
	public ResponseEntity<ApiErrorResponse> handleTooManyRequests(TooManyRequestsException ex) {
		return buildErrorResponse(HttpStatus.TOO_MANY_REQUESTS, ex.getMessage(), null);
	}

	@ExceptionHandler(ChatModerationException.class)
	public ResponseEntity<ApiErrorResponse> handleChatModeration(ChatModerationException ex) {
		return buildErrorResponse(HttpStatus.valueOf(422), ex.getMessage(), null);
	}

	@ExceptionHandler(AiProviderException.class)
	public ResponseEntity<ApiErrorResponse> handleAiProviderError(AiProviderException ex) {
		return buildErrorResponse(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), null);
	}

	@ExceptionHandler(InvalidCredentialsException.class)
	public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(InvalidCredentialsException ex) {
		return buildErrorResponse(HttpStatus.UNAUTHORIZED, ex.getMessage(), null);
	}

	@ExceptionHandler(DuplicateKeyException.class)
	public ResponseEntity<ApiErrorResponse> handleDuplicateKey(DuplicateKeyException ex) {
		return buildErrorResponse(HttpStatus.CONFLICT, "Email is already registered", null);
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		for (FieldError error : ex.getBindingResult().getFieldErrors()) {
			fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
		}
		return buildErrorResponse(HttpStatus.BAD_REQUEST, "Validation failed", fieldErrors);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
		String message = "Invalid value for parameter '" + ex.getName() + "'";
		return buildErrorResponse(HttpStatus.BAD_REQUEST, message, null);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex) {
		return buildErrorResponse(HttpStatus.BAD_REQUEST, "Malformed request body", null);
	}

	private static ResponseEntity<ApiErrorResponse> buildErrorResponse(
			HttpStatus status, String message, Map<String, String> fieldErrors) {
		ApiErrorResponse body = new ApiErrorResponse(
				Instant.now(),
				status.value(),
				status.getReasonPhrase(),
				message,
				fieldErrors);
		return ResponseEntity.status(status).body(body);
	}
}
