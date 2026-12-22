package com.krikbuzz.backend.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * Unit tests for {@link Match} defaults, validation rules, and MongoDB mapping metadata.
 */
class MatchTest {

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
		Match match = new Match();

		assertEquals(MatchStatus.UPCOMING, match.getStatus());
		assertEquals(0, match.getTeamAScore());
		assertEquals(0, match.getTeamAWickets());
		assertEquals(0.0, match.getTeamAOvers());
		assertEquals(0, match.getTeamBScore());
		assertEquals(0, match.getTeamBWickets());
		assertEquals(0.0, match.getTeamBOvers());
		assertEquals(1, match.getCurrentInnings());
		assertNotNull(match.getCreatedAt());
	}

	@Test
	void validMatchPassesValidation() {
		Match match = new Match("India", "Australia", "Wankhede Stadium", MatchType.ODI);
		match.setTossWinner("India");
		match.setTossDecision(TossDecision.BAT);

		Set<ConstraintViolation<Match>> violations = validator.validate(match);

		assertTrue(violations.isEmpty());
	}

	@Test
	void invalidMatchFieldsProduceConstraintViolations() {
		Match match = new Match("", "A", " ", null);
		match.setTeamAScore(-1);
		match.setTeamAWickets(11);
		match.setTeamAOvers(-0.1);
		match.setTeamBScore(-5);
		match.setTeamBWickets(-1);
		match.setTeamBOvers(-1.0);
		match.setCurrentInnings(0);
		match.setStatus(null);
		match.setCreatedAt(null);

		Set<ConstraintViolation<Match>> violations = validator.validate(match);

		assertTrue(violations.size() >= 12);
	}

	@Test
	void matchDocumentTargetsMatchesCollection() {
		Document document = Match.class.getAnnotation(Document.class);
		assertNotNull(document);
		assertEquals("matches", document.collection());
	}
}
