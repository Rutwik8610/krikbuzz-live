package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import java.time.Instant;

/**
 * Public response payload returned after successful user registration.
 *
 * <p>Excludes sensitive fields such as the password hash.
 */
public record RegisterResponse(
		String id,
		String username,
		String email,
		UserRole role,
		Instant createdAt) {

	public static RegisterResponse from(User user) {
		return new RegisterResponse(
				user.getId(),
				user.getUsername(),
				user.getEmail(),
				user.getRole(),
				user.getCreatedAt());
	}
}
