package com.krikbuzz.backend.exception;

/**
 * Exception thrown when a fan chat message is rejected by moderation rules (HTTP 422).
 */
public class ChatModerationException extends RuntimeException {

	public ChatModerationException(String message) {
		super(message);
	}
}
