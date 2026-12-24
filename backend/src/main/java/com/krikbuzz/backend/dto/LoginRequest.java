package com.krikbuzz.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for authenticating an existing user with email and password.
 */
public record LoginRequest(
		@NotBlank(message = "Email is required")
		@Email(message = "Email must be valid")
		String email,

		@NotBlank(message = "Password is required")
		String password) {
}
