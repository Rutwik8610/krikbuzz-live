package com.krikbuzz.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for asking an AI question about a specific match.
 */
public record AskMatchRequest(
		@NotBlank(message = "Question is required")
		@Size(min = 3, max = 300, message = "Question must be between 3 and 300 characters")
		String question) {
}
