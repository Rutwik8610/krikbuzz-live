package com.krikbuzz.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for sending a fan chat message.
 * Sender identity is derived strictly from the authenticated JWT principal.
 */
public record SendChatMessageRequest(
		@NotBlank(message = "Message content is required")
		@Size(min = 1, max = 300, message = "Message must be between 1 and 300 characters")
		String content) {
}
