package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.UserRole;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload for updating a user's authorization role.
 */
public record UpdateUserRoleRequest(
		@NotNull(message = "Role is required")
		UserRole role) {
}
