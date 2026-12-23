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
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Unit tests for {@link Ball} defaults, validation rules, and MongoDB index metadata.
 */
class BallTest {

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
	void defaultConstructorSetsSensibleDefaults() {
		Ball ball = new Ball();

		assertEquals(1, ball.getInnings());
		assertEquals(0, ball.getOverNumber());
		assertEquals(1, ball.getBallNumber());
		assertEquals(1L, ball.getSequenceNumber());
		assertEquals(0, ball.getRunsScored());
		assertEquals(0, ball.getExtras());
		assertEquals(ExtraType.NONE, ball.getExtraType());
		assertFalse(ball.isWicket());
		assertNotNull(ball.getCreatedAt());
	}

	@Test
	void validBallPassesValidation() {
		Ball ball = new Ball("match-1", 1, 0, 1, 1L, "Rohit Sharma", "Mitchell Starc");
		ball.setRunsScored(4);
		ball.setCommentary("Cracking cover drive for four!");

		Set<ConstraintViolation<Ball>> violations = validator.validate(ball);

		assertTrue(violations.isEmpty());
	}

	@Test
	void invalidBallFieldsProduceConstraintViolations() {
		Ball ball = new Ball("", 0, -1, 7, 0L, "A", " ");
		ball.setRunsScored(7);
		ball.setExtras(-1);
		ball.setExtraType(null);
		ball.setCreatedAt(null);

		Set<ConstraintViolation<Ball>> violations = validator.validate(ball);

		assertTrue(violations.size() >= 9);
	}

	@Test
	void ballDocumentAndUniqueMatchSequenceIndexAreConfigured() {
		Document document = Ball.class.getAnnotation(Document.class);
		assertNotNull(document);
		assertEquals("balls", document.collection());

		CompoundIndex compoundIndex = Ball.class.getAnnotation(CompoundIndex.class);
		assertNotNull(compoundIndex);
		assertTrue(compoundIndex.unique());
		assertTrue(compoundIndex.def().contains("matchId"));
		assertTrue(compoundIndex.def().contains("sequenceNumber"));
	}
}
