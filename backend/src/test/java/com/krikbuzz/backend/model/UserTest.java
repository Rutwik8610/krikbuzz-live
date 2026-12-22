package com.krikbuzz.backend.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.Set;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Unit tests for {@link User} validation, defaults, normalization, and MongoDB mapping metadata.
 */
class UserTest {

	private static ValidatorFactory validatorFactory;
	private static Validator validator;

	@BeforeAll
	static void setUpValidator() {
		validatorFactory = Validation.buildDefaultValidatorFactory();
		validator = validatorFactory.getValidator();
	}

	@AfterAll
	static void tearDownValidator() {
		if (validatorFactory != null) {
			validatorFactory.close();
		}
	}

	@Test
	void validUserHasNoConstraintViolations() {
		User user = new User("cricket_fan", "Fan@Example.com", "$2a$10$hashedvalue", UserRole.FAN);

		Set<ConstraintViolation<User>> violations = validator.validate(user);

		assertTrue(violations.isEmpty());
		assertEquals("fan@example.com", user.getEmail());
		assertEquals(UserRole.FAN, user.getRole());
		assertNotNull(user.getCreatedAt());
	}

	@Test
	void defaultConstructorSetsFanRoleAndCreatedAt() {
		User user = new User();

		assertEquals(UserRole.FAN, user.getRole());
		assertNotNull(user.getCreatedAt());
	}

	@Test
	void invalidFieldsProduceConstraintViolations() {
		User user = new User("ab", "not-an-email", " ", null);
		user.setRole(null);
		user.setCreatedAt(null);

		Set<ConstraintViolation<User>> violations = validator.validate(user);

		assertEquals(5, violations.size());
	}

	@Test
	void toStringDoesNotExposePasswordHash() {
		String secretHash = "$2a$10$supersecrethashvalue";
		User user = new User("admin_user", "admin@example.com", secretHash, UserRole.ADMIN);

		String rendered = user.toString();

		assertFalse(rendered.contains(secretHash));
		assertTrue(rendered.contains("admin@example.com"));
	}

	@Test
	void userDocumentAndUniqueEmailIndexAnnotationsAreConfigured() throws NoSuchFieldException {
		Document documentAnnotation = User.class.getAnnotation(Document.class);
		assertNotNull(documentAnnotation);
		assertEquals("users", documentAnnotation.collection());

		Indexed emailIndex = User.class.getDeclaredField("email").getAnnotation(Indexed.class);
		assertNotNull(emailIndex);
		assertTrue(emailIndex.unique());
	}
}
