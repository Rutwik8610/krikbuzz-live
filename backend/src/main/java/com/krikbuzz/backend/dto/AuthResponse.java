package com.krikbuzz.backend.dto;

/**
 * Response payload returned upon successful login containing the JWT access token and user summary.
 */
public record AuthResponse(
		String accessToken,
		String tokenType,
		long expiresInMs,
		RegisterResponse user) {

	public static AuthResponse bearer(String accessToken, long expiresInMs, RegisterResponse user) {
		return new AuthResponse(accessToken, "Bearer", expiresInMs, user);
	}
}
