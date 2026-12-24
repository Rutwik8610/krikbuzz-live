package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.dto.AuthResponse;
import com.krikbuzz.backend.dto.LoginRequest;
import com.krikbuzz.backend.dto.RegisterRequest;
import com.krikbuzz.backend.dto.RegisterResponse;
import com.krikbuzz.backend.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for authentication, registration, and current-user endpoints.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	/**
	 * Registers a new fan account.
	 *
	 * @param request validated registration request
	 * @return {@code 201 Created} with the created user summary
	 */
	@PostMapping("/register")
	public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
		RegisterResponse response = authService.register(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}

	/**
	 * Authenticates a user and returns a signed JWT access token.
	 *
	 * @param request validated login request
	 * @return {@code 200 OK} with JWT access token and user summary
	 */
	@PostMapping("/login")
	public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
		return ResponseEntity.ok(authService.login(request));
	}

	/**
	 * Returns the authenticated user's profile summary.
	 *
	 * @param authentication current Spring Security authentication
	 * @return {@code 200 OK} with user summary
	 */
	@GetMapping("/me")
	public ResponseEntity<RegisterResponse> me(Authentication authentication) {
		return ResponseEntity.ok(authService.getCurrentUser(authentication.getName()));
	}
}
