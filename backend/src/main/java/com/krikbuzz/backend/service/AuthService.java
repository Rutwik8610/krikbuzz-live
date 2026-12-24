package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.AuthResponse;
import com.krikbuzz.backend.dto.LoginRequest;
import com.krikbuzz.backend.dto.RegisterRequest;
import com.krikbuzz.backend.dto.RegisterResponse;
import com.krikbuzz.backend.exception.DuplicateEmailException;
import com.krikbuzz.backend.exception.InvalidCredentialsException;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.security.JwtService;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Application service handling user registration, login, and profile lookup.
 */
@Service
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;

	public AuthService(
			UserRepository userRepository,
			PasswordEncoder passwordEncoder,
			JwtService jwtService) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
	}

	/**
	 * Registers a new user with the {@link UserRole#FAN} role and a BCrypt-hashed password.
	 *
	 * @param request validated registration payload
	 * @return public registration response without password data
	 * @throws DuplicateEmailException if an account with the email already exists
	 */
	public RegisterResponse register(RegisterRequest request) {
		String normalizedEmail = normalizeEmail(request.email());
		if (userRepository.existsByEmail(normalizedEmail)) {
			throw new DuplicateEmailException("Email is already registered");
		}

		String hashedPassword = passwordEncoder.encode(request.password());
		User user = new User(request.username(), normalizedEmail, hashedPassword, UserRole.FAN);

		try {
			User saved = userRepository.save(user);
			return RegisterResponse.from(saved);
		} catch (DuplicateKeyException ex) {
			throw new DuplicateEmailException("Email is already registered");
		}
	}

	/**
	 * Authenticates a user by email and password and issues a signed JWT access token.
	 *
	 * @param request validated login credentials
	 * @return JWT access token and user summary
	 * @throws InvalidCredentialsException if the email or password is invalid
	 */
	public AuthResponse login(LoginRequest request) {
		String normalizedEmail = normalizeEmail(request.email());
		User user = userRepository.findByEmail(normalizedEmail)
				.orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

		if (!passwordEncoder.matches(request.password(), user.getPassword())) {
			throw new InvalidCredentialsException("Invalid email or password");
		}

		String token = jwtService.generateToken(user);
		return AuthResponse.bearer(token, jwtService.getExpirationMs(), RegisterResponse.from(user));
	}

	/**
	 * Returns the public user summary for the authenticated user's email.
	 *
	 * @param email authenticated user's email
	 * @return user summary
	 */
	public RegisterResponse getCurrentUser(String email) {
		String normalizedEmail = normalizeEmail(email);
		User user = userRepository.findByEmail(normalizedEmail)
				.orElseThrow(() -> new InvalidCredentialsException("Authenticated user not found"));
		return RegisterResponse.from(user);
	}

	private static String normalizeEmail(String email) {
		return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
	}
}
