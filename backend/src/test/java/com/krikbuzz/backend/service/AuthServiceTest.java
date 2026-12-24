package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Unit tests for {@link AuthService}.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

	@Mock
	private UserRepository userRepository;

	@Mock
	private PasswordEncoder passwordEncoder;

	@Mock
	private JwtService jwtService;

	@InjectMocks
	private AuthService authService;

	@Test
	void registerHashesPasswordAssignsFanRoleAndReturnsResponse() {
		RegisterRequest request = new RegisterRequest("virat_fan", "Virat@Example.com", "StrongPass123!");
		when(userRepository.existsByEmail("virat@example.com")).thenReturn(false);
		when(passwordEncoder.encode("StrongPass123!")).thenReturn("$2a$10$encodedHash");
		when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
			User user = invocation.getArgument(0);
			user.setId("user-123");
			return user;
		});

		RegisterResponse response = authService.register(request);

		ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
		verify(userRepository).save(userCaptor.capture());
		User savedUser = userCaptor.getValue();

		assertEquals("$2a$10$encodedHash", savedUser.getPassword());
		assertEquals(UserRole.FAN, savedUser.getRole());
		assertEquals("virat@example.com", savedUser.getEmail());

		assertEquals("user-123", response.id());
		assertEquals("virat_fan", response.username());
		assertEquals("virat@example.com", response.email());
		assertEquals(UserRole.FAN, response.role());
		assertNotNull(response.createdAt());
	}

	@Test
	void registerThrowsDuplicateEmailExceptionWhenEmailExists() {
		RegisterRequest request = new RegisterRequest("virat_fan", "Virat@Example.com", "StrongPass123!");
		when(userRepository.existsByEmail("virat@example.com")).thenReturn(true);

		assertThrows(DuplicateEmailException.class, () -> authService.register(request));

		verify(passwordEncoder, never()).encode(any());
		verify(userRepository, never()).save(any());
	}

	@Test
	void registerMapsDuplicateKeyExceptionToDuplicateEmailException() {
		RegisterRequest request = new RegisterRequest("virat_fan", "virat@example.com", "StrongPass123!");
		when(userRepository.existsByEmail("virat@example.com")).thenReturn(false);
		when(passwordEncoder.encode("StrongPass123!")).thenReturn("$2a$10$encodedHash");
		when(userRepository.save(any(User.class))).thenThrow(new DuplicateKeyException("duplicate key"));

		assertThrows(DuplicateEmailException.class, () -> authService.register(request));
	}

	@Test
	void loginReturnsBearerTokenForValidCredentials() {
		User user = new User("virat_fan", "virat@example.com", "$2a$10$encodedHash", UserRole.FAN);
		user.setId("user-123");
		when(userRepository.findByEmail("virat@example.com")).thenReturn(Optional.of(user));
		when(passwordEncoder.matches("StrongPass123!", "$2a$10$encodedHash")).thenReturn(true);
		when(jwtService.generateToken(user)).thenReturn("jwt-token-value");
		when(jwtService.getExpirationMs()).thenReturn(86400000L);

		AuthResponse response = authService.login(new LoginRequest("Virat@Example.com", "StrongPass123!"));

		assertEquals("jwt-token-value", response.accessToken());
		assertEquals("Bearer", response.tokenType());
		assertEquals("virat@example.com", response.user().email());
	}

	@Test
	void loginThrowsInvalidCredentialsWhenUserMissingOrPasswordMismatch() {
		when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());
		assertThrows(InvalidCredentialsException.class,
				() -> authService.login(new LoginRequest("missing@example.com", "Pass123!")));

		User user = new User("virat_fan", "virat@example.com", "$2a$10$encodedHash", UserRole.FAN);
		when(userRepository.findByEmail("virat@example.com")).thenReturn(Optional.of(user));
		when(passwordEncoder.matches("WrongPass!", "$2a$10$encodedHash")).thenReturn(false);
		assertThrows(InvalidCredentialsException.class,
				() -> authService.login(new LoginRequest("virat@example.com", "WrongPass!")));
	}
}
