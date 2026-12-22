package com.krikbuzz.backend.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Integration tests for {@link UserRepository} queries against MongoDB.
 */
@SpringBootTest
class UserRepositoryTest {

	@Autowired
	private UserRepository userRepository;

	private String createdUserId;

	@AfterEach
	void cleanUp() {
		if (createdUserId != null) {
			userRepository.deleteById(createdUserId);
			createdUserId = null;
		}
	}

	@Test
	void findByEmailAndExistsByEmailReturnSavedUser() {
		String email = "test-" + UUID.randomUUID() + "@krikbuzz.local";
		User saved = userRepository.save(new User("test_fan", email, "$2a$10$hashedpassword", UserRole.FAN));
		createdUserId = saved.getId();

		assertNotNull(createdUserId);
		assertTrue(userRepository.existsByEmail(email));
		assertFalse(userRepository.existsByEmail("missing-" + email));

		Optional<User> found = userRepository.findByEmail(email);
		assertTrue(found.isPresent());
		assertEquals("test_fan", found.get().getUsername());
		assertEquals(UserRole.FAN, found.get().getRole());
	}
}
