package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.config.PredictionPointsProperties;
import com.krikbuzz.backend.dto.PredictionResponse;
import com.krikbuzz.backend.dto.SubmitPredictionRequest;
import com.krikbuzz.backend.exception.InvalidMatchConfigurationException;
import com.krikbuzz.backend.exception.ResourceConflictException;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.Prediction;
import com.krikbuzz.backend.model.PredictionCategory;
import com.krikbuzz.backend.model.PredictionStatus;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.PredictionRepository;
import com.krikbuzz.backend.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/**
 * Unit tests for {@link PredictionService}.
 */
@ExtendWith(MockitoExtension.class)
class PredictionServiceTest {

	@Mock
	private PredictionRepository predictionRepository;

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private BallRepository ballRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private MongoOperations mongoOperations;

	@Spy
	private PredictionPointsProperties pointsConfig = new PredictionPointsProperties();

	@InjectMocks
	private PredictionService predictionService;

	@Test
	void submitPredictionRejectsDuplicateCategory() {
		Match match = upcomingMatch("m-1");
		User fan = fanUser("u-1");
		when(matchRepository.findById("m-1")).thenReturn(Optional.of(match));
		when(userRepository.findByEmail("fan@krikbuzz.com")).thenReturn(Optional.of(fan));
		when(predictionRepository.existsByMatchIdAndUserIdAndCategoryAndTargetInningsAndTargetOverNumberAndTargetSequenceNumber(
				"m-1", "u-1", PredictionCategory.MATCH_WINNER, null, null, null)).thenReturn(true);

		assertThrows(
				ResourceConflictException.class,
				() -> predictionService.submitPrediction(
						"m-1",
						"fan@krikbuzz.com",
						new SubmitPredictionRequest(PredictionCategory.MATCH_WINNER, "India")));
	}

	@Test
	void submitPredictionRejectsWhenDeadlinePassed() {
		Match match = upcomingMatch("m-1");
		match.setPredictionDeadline(Instant.now().minusSeconds(60));
		User fan = fanUser("u-1");
		when(matchRepository.findById("m-1")).thenReturn(Optional.of(match));
		when(userRepository.findByEmail("fan@krikbuzz.com")).thenReturn(Optional.of(fan));

		assertThrows(
				ResourceConflictException.class,
				() -> predictionService.submitPrediction(
						"m-1",
						"fan@krikbuzz.com",
						new SubmitPredictionRequest(PredictionCategory.MATCH_WINNER, "India")));
	}

	@Test
	void submitPredictionRejectsUnknownTeamAndUnknownPlayer() {
		Match match = upcomingMatch("m-1");
		User fan = fanUser("u-1");
		when(matchRepository.findById("m-1")).thenReturn(Optional.of(match));
		when(userRepository.findByEmail("fan@krikbuzz.com")).thenReturn(Optional.of(fan));
		when(ballRepository.findByMatchIdOrderBySequenceNumberAsc("m-1")).thenReturn(List.of());

		assertThrows(
				InvalidMatchConfigurationException.class,
				() -> predictionService.submitPrediction(
						"m-1",
						"fan@krikbuzz.com",
						new SubmitPredictionRequest(PredictionCategory.MATCH_WINNER, "England")));

		assertThrows(
				InvalidMatchConfigurationException.class,
				() -> predictionService.submitPrediction(
						"m-1",
						"fan@krikbuzz.com",
						new SubmitPredictionRequest(PredictionCategory.TOP_BATSMAN, "Unknown Player")));
	}

	@Test
	void submitPredictionNormalizesAndSavesValidPick() {
		Match match = upcomingMatch("m-1");
		User fan = fanUser("u-1");
		when(matchRepository.findById("m-1")).thenReturn(Optional.of(match));
		when(userRepository.findByEmail("fan@krikbuzz.com")).thenReturn(Optional.of(fan));
		when(predictionRepository.save(any(Prediction.class))).thenAnswer(inv -> {
			Prediction p = inv.getArgument(0);
			p.setId("p-1");
			return p;
		});

		PredictionResponse saved = predictionService.submitPrediction(
				"m-1",
				"fan@krikbuzz.com",
				new SubmitPredictionRequest(PredictionCategory.MATCH_WINNER, "india"));

		assertEquals("India", saved.predictedValue());
		assertEquals(PredictionStatus.PENDING, saved.status());
		verify(mongoOperations).updateFirst(any(Query.class), any(Update.class), eq(User.class));
	}

	@Test
	void evaluateMatchPredictionsAwardsPointsWithoutDuplicatingAndIgnoresRunOutForBowler() {
		Match match = upcomingMatch("m-1");
		match.setStatus(MatchStatus.COMPLETED);
		match.setTeamAScore(180);
		match.setTeamBScore(165);

		Ball b1 = new Ball("m-1", 1, 0, 1, 1L, "Virat Kohli", "Mitchell Starc");
		b1.setRunsScored(6);
		Ball b2 = new Ball("m-1", 1, 0, 2, 2L, "Rohit Sharma", "Pat Cummins");
		b2.setRunsScored(4);
		b2.setWicket(true);
		b2.setWicketType("RUN_OUT");
		Ball b3 = new Ball("m-1", 2, 0, 1, 3L, "Steve Smith", "Jasprit Bumrah");
		b3.setWicket(true);
		b3.setWicketType("BOWLED");

		Prediction pWinner = new Prediction("m-1", "u-1", "fan1", PredictionCategory.MATCH_WINNER, "India");
		pWinner.setId("p-1");
		Prediction pBatsman = new Prediction("m-1", "u-1", "fan1", PredictionCategory.TOP_BATSMAN, "Virat Kohli");
		pBatsman.setId("p-2");
		Prediction pBowler = new Prediction("m-1", "u-1", "fan1", PredictionCategory.HIGHEST_WICKET_TAKER, "Pat Cummins");
		pBowler.setId("p-3");
		Prediction pRuns = new Prediction("m-1", "u-1", "fan1", PredictionCategory.TOTAL_MATCH_RUNS, "340");
		pRuns.setId("p-4");

		when(predictionRepository.findByMatchIdAndEvaluatedFalse("m-1"))
				.thenReturn(List.of(pWinner, pBatsman, pBowler, pRuns));
		when(ballRepository.findByMatchIdOrderBySequenceNumberAsc("m-1"))
				.thenReturn(List.of(b1, b2, b3));
		when(mongoOperations.findAndModify(
				any(Query.class),
				any(Update.class),
				any(FindAndModifyOptions.class),
				eq(Prediction.class)))
				.thenReturn(pWinner, pBatsman, pBowler, pRuns);

		predictionService.evaluateMatchPredictions(match);

		// pWinner (50), pBatsman (40), pRuns diff=5 (35) award points; pBowler (RUN_OUT not credited to Cummins) gets 0
		verify(mongoOperations, times(3)).updateFirst(any(Query.class), any(Update.class), eq(User.class));
	}

	@Test
	void evaluateMatchPredictionsSkipsUserPointsWhenAtomicTransitionReturnsNull() {
		Match match = upcomingMatch("m-1");
		match.setStatus(MatchStatus.COMPLETED);
		match.setTeamAScore(150);
		match.setTeamBScore(150);

		Prediction pWinner = new Prediction("m-1", "u-1", "fan1", PredictionCategory.MATCH_WINNER, "India");
		pWinner.setId("p-1");

		when(predictionRepository.findByMatchIdAndEvaluatedFalse("m-1"))
				.thenReturn(List.of(pWinner));
		when(ballRepository.findByMatchIdOrderBySequenceNumberAsc("m-1")).thenReturn(List.of());
		when(mongoOperations.findAndModify(
				any(Query.class),
				any(Update.class),
				any(FindAndModifyOptions.class),
				eq(Prediction.class)))
				.thenReturn(null);

		predictionService.evaluateMatchPredictions(match);

		verify(mongoOperations, never()).updateFirst(any(Query.class), any(Update.class), eq(User.class));
	}

	@Test
	void nextOverPredictionLocksWhenFirstWideDeliveryIsRecorded() {
		Match match = upcomingMatch("m-1");
		match.setStatus(MatchStatus.LIVE);
		match.setTeamAOvers(0.0);
		User fan = fanUser("u-1");
		Ball wideBall = new Ball("m-1", 1, 0, 1, 1L, "Rohit Sharma", "Mitchell Starc");
		wideBall.setExtraType(ExtraType.WIDE);
		wideBall.setExtras(1);

		when(matchRepository.findById("m-1")).thenReturn(Optional.of(match));
		when(userRepository.findByEmail("fan@krikbuzz.com")).thenReturn(Optional.of(fan));
		when(ballRepository.findByMatchIdAndInningsAndOverNumberOrderBySequenceNumberAsc("m-1", 1, 0))
				.thenReturn(List.of(wideBall));

		assertThrows(
				ResourceConflictException.class,
				() -> predictionService.submitPrediction(
						"m-1",
						"fan@krikbuzz.com",
						new SubmitPredictionRequest(PredictionCategory.NEXT_OVER_RUNS, "6-10", 1, 0, null)));
	}

	@Test
	void evaluateAfterDeliverySettlesNextBallAndCompletedOverWithExtrasAndExactVsRangePoints() {
		Match match = upcomingMatch("m-1");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(1);
		match.setTeamAOvers(1.0);

		Ball b1 = new Ball("m-1", 1, 0, 1, 1L, "Rohit Sharma", "Mitchell Starc");
		b1.setExtraType(ExtraType.WIDE);
		b1.setExtras(1);
		Ball b2 = new Ball("m-1", 1, 0, 1, 2L, "Rohit Sharma", "Mitchell Starc");
		b2.setRunsScored(4);
		Ball b3 = new Ball("m-1", 1, 0, 2, 3L, "Rohit Sharma", "Mitchell Starc");
		Ball b4 = new Ball("m-1", 1, 0, 3, 4L, "Rohit Sharma", "Mitchell Starc");
		Ball b5 = new Ball("m-1", 1, 0, 4, 5L, "Rohit Sharma", "Mitchell Starc");
		Ball b6 = new Ball("m-1", 1, 0, 5, 6L, "Rohit Sharma", "Mitchell Starc");
		Ball b7 = new Ball("m-1", 1, 0, 6, 7L, "Rohit Sharma", "Mitchell Starc");
		b7.setRunsScored(6);
		b7.setWicket(false);

		Prediction nextBallSix = new Prediction("m-1", "u-1", "fan1", PredictionCategory.NEXT_BALL_SIX, "YES");
		nextBallSix.setId("pb-1");
		nextBallSix.setTargetSequenceNumber(7L);

		Prediction overRunsExact = new Prediction("m-1", "u-1", "fan1", PredictionCategory.NEXT_OVER_RUNS, "11");
		overRunsExact.setId("po-1");
		overRunsExact.setTargetInnings(1);
		overRunsExact.setTargetOverNumber(0);

		Prediction overRunsRange = new Prediction("m-1", "u-2", "fan2", PredictionCategory.NEXT_OVER_RUNS, "11-15");
		overRunsRange.setId("po-2");
		overRunsRange.setTargetInnings(1);
		overRunsRange.setTargetOverNumber(0);

		when(predictionRepository.findByMatchIdAndEvaluatedFalseAndTargetSequenceNumber("m-1", 7L))
				.thenReturn(List.of(nextBallSix));
		when(ballRepository.findByMatchIdAndInningsAndOverNumberOrderBySequenceNumberAsc("m-1", 1, 0))
				.thenReturn(List.of(b1, b2, b3, b4, b5, b6, b7));
		when(predictionRepository.findByMatchIdAndEvaluatedFalseAndTargetInningsAndTargetOverNumber("m-1", 1, 0))
				.thenReturn(List.of(overRunsExact, overRunsRange));
		when(mongoOperations.findAndModify(
				any(Query.class),
				any(Update.class),
				any(FindAndModifyOptions.class),
				eq(Prediction.class)))
				.thenReturn(nextBallSix, overRunsExact, overRunsRange);

		predictionService.evaluateAfterDelivery(match, match, b7);

		// 3 winning/partial predictions should increment user points
		verify(mongoOperations, times(3)).updateFirst(any(Query.class), any(Update.class), eq(User.class));
	}

	private static Match upcomingMatch(String id) {
		Match match = new Match("India", "Australia", "MCG", MatchType.T20);
		match.setId(id);
		match.setStatus(MatchStatus.UPCOMING);
		return match;
	}

	private static User fanUser(String id) {
		User user = new User("fan1", "fan@krikbuzz.com", "hashed", UserRole.FAN);
		user.setId(id);
		return user;
	}
}
