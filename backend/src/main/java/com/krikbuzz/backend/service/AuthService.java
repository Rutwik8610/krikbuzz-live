package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.RegisterRequest;
import com.krikbuzz.backend.dto.RegisterResponse;
import com.krikbuzz.backend.exception.DuplicateEmailException;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.UserRepository;
import java.util.Locale;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Application service handling user registration workflows.
 */
@Service
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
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

	private static String normalizeEmail(String email) {
		return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
	}
}
