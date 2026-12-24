package com.krikbuzz.backend.service;

import com.krikbuzz.backend.config.PredictionPointsProperties;
import com.krikbuzz.backend.dto.PredictionOptionsResponse;
import com.krikbuzz.backend.dto.PredictionResponse;
import com.krikbuzz.backend.dto.SubmitPredictionRequest;
import com.krikbuzz.backend.exception.InvalidMatchConfigurationException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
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
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.PredictionRepository;
import com.krikbuzz.backend.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Service handling fan prediction submission, validation, locking, and automated evaluation
 * across match, innings, over, and ball-by-ball scopes.
 */
@Service
public class PredictionService {

	public static final int POINTS_MATCH_WINNER = 50;
	public static final int POINTS_TOP_BATSMAN = 40;
	public static final int POINTS_HIGHEST_WICKET_TAKER = 40;
	public static final int POINTS_TOTAL_RUNS_EXACT = 60;
	public static final int POINTS_TOTAL_RUNS_CLOSE_10 = 35;
	public static final int POINTS_TOTAL_RUNS_CLOSE_25 = 15;

	private static final Pattern RANGE_PATTERN = Pattern.compile("^(\\d+)-(\\d+)$");
	private static final Pattern PLUS_PATTERN = Pattern.compile("^(\\d+)\\+$");

	private static final Map<String, List<String>> BUILT_IN_SQUADS = Map.of(
			"india", List.of(
					"Rohit Sharma", "Shubman Gill", "Virat Kohli", "Suryakumar Yadav",
					"Rishabh Pant", "Hardik Pandya", "Ravindra Jadeja", "Axar Patel",
					"Kuldeep Yadav", "Jasprit Bumrah", "Mohammed Siraj"),
			"australia", List.of(
					"Travis Head", "Mitchell Marsh", "Steve Smith", "Glenn Maxwell",
					"Marcus Stoinis", "Josh Inglis", "Tim David", "Pat Cummins",
					"Mitchell Starc", "Adam Zampa", "Josh Hazlewood"));

	private final PredictionRepository predictionRepository;
	private final MatchRepository matchRepository;
	private final BallRepository ballRepository;
	private final UserRepository userRepository;
	private final MongoOperations mongoOperations;
	private final PredictionPointsProperties pointsConfig;

	public PredictionService(
			PredictionRepository predictionRepository,
			MatchRepository matchRepository,
			BallRepository ballRepository,
			UserRepository userRepository,
			MongoOperations mongoOperations,
			PredictionPointsProperties pointsConfig) {
		this.predictionRepository = predictionRepository;
		this.matchRepository = matchRepository;
		this.ballRepository = ballRepository;
		this.userRepository = userRepository;
		this.mongoOperations = mongoOperations;
		this.pointsConfig = pointsConfig;
	}

	@PostConstruct
	void migrateLegacyPredictionIndex() {
		try {
			mongoOperations.indexOps(Prediction.class).dropIndex("match_user_category_unique_idx");
		} catch (RuntimeException ignored) {
			// Legacy index not present
		}
	}

	/**
	 * Submits a fan prediction for a match, innings, over, or next delivery before its lock point.
	 */
	public PredictionResponse submitPrediction(
			String matchId, String userEmail, SubmitPredictionRequest request) {
		Match match = findMatchOrThrow(matchId);
		User user = findUserByEmailOrThrow(userEmail);

		PredictionCategory category = request.category();
		TargetCoordinates target = resolveAndValidateTarget(match, category, request);

		if (predictionRepository
				.existsByMatchIdAndUserIdAndCategoryAndTargetInningsAndTargetOverNumberAndTargetSequenceNumber(
						matchId,
						user.getId(),
						category,
						target.innings(),
						target.overNumber(),
						target.sequenceNumber())) {
			throw new ResourceConflictException(
					"You have already submitted a prediction for " + category);
		}

		String normalizedValue = validateAndNormalizePrediction(match, category, request.predictedValue());

		Prediction prediction = new Prediction(
				matchId,
				user.getId(),
				user.getUsername(),
				category,
				normalizedValue);
		prediction.setTargetInnings(target.innings());
		prediction.setTargetOverNumber(target.overNumber());
		prediction.setTargetSequenceNumber(target.sequenceNumber());

		Prediction saved;
		try {
			saved = predictionRepository.save(prediction);
		} catch (DuplicateKeyException ex) {
			throw new ResourceConflictException(
					"You have already submitted a prediction for " + category);
		}

		mongoOperations.updateFirst(
				Query.query(Criteria.where("_id").is(user.getId())),
				new Update().inc("totalPredictions", 1),
				User.class);

		return PredictionResponse.from(saved);
	}

	/**
	 * Returns all predictions submitted by the authenticated user for a match (newest first).
	 */
	public List<PredictionResponse> getUserPredictionsForMatch(String matchId, String userEmail) {
		findMatchOrThrow(matchId);
		User user = findUserByEmailOrThrow(userEmail);
		return predictionRepository.findByMatchIdAndUserIdOrderByCreatedAtDesc(matchId, user.getId())
				.stream()
				.map(PredictionResponse::from)
				.toList();
	}

	/**
	 * Returns available teams, resolved players, live target coordinates, and lock metadata.
	 */
	public PredictionOptionsResponse getPredictionOptions(String matchId) {
		Match match = findMatchOrThrow(matchId);
		List<String> players = List.copyOf(resolveValidPlayers(match).values());
		boolean activeForLive = isActiveForLivePredictions(match);

		Long nextSeq = activeForLive ? computeNextSequenceNumber(match.getId()) : null;
		OverTarget overTarget = activeForLive ? computeNextPredictableOver(match) : null;
		Integer nextInnings = activeForLive ? computeNextPredictableInnings(match) : null;

		return new PredictionOptionsResponse(
				match.getId(),
				match.getTeamA(),
				match.getTeamB(),
				players,
				match.getStatus(),
				match.getPredictionDeadline(),
				isMatchLevelLocked(match),
				match.getCurrentInnings(),
				nextSeq,
				overTarget == null ? null : overTarget.overNumber(),
				overTarget == null ? null : overTarget.innings(),
				nextInnings,
				powerplayOversFor(match.getMatchType()),
				buildPointsMap());
	}

	/**
	 * Evaluates ball-by-ball, over-based, innings, and match predictions after a delivery is recorded.
	 */
	public void evaluateAfterDelivery(Match previousMatch, Match updatedMatch, Ball savedBall) {
		if (updatedMatch == null || savedBall == null) {
			return;
		}
		String matchId = updatedMatch.getId();

		// 1. Evaluate Next-Ball predictions targeting this delivery's sequenceNumber
		evaluateNextBallPredictions(matchId, savedBall);

		// 2. Check over completion (handling wides/no-balls properly)
		int deliveryInnings = savedBall.getInnings();
		int deliveryOver = savedBall.getOverNumber();
		List<Ball> overBalls = ballRepository
				.findByMatchIdAndInningsAndOverNumberOrderBySequenceNumberAsc(
						matchId, deliveryInnings, deliveryOver);
		long legalBallsInOver = overBalls.stream().filter(PredictionService::isLegalBall).count();

		if (legalBallsInOver == 6) {
			evaluateNextOverPredictions(matchId, deliveryInnings, deliveryOver, overBalls);

			int powerplayOvers = powerplayOversFor(updatedMatch.getMatchType());
			if (deliveryOver == powerplayOvers - 1) {
				evaluatePowerplayPredictions(updatedMatch, deliveryInnings);
			}
		}

		// 3. Check innings transition or match completion
		int prevInnings = previousMatch != null ? previousMatch.getCurrentInnings() : deliveryInnings;
		boolean inningsEnded = updatedMatch.getCurrentInnings() > prevInnings
				|| updatedMatch.getStatus() == MatchStatus.COMPLETED;
		if (inningsEnded) {
			evaluatePowerplayPredictions(updatedMatch, prevInnings);
			evaluateInningsTotalPredictions(updatedMatch, prevInnings);
			voidIncompleteOverPredictionsForInnings(matchId, prevInnings);
		}

		if (updatedMatch.getStatus() == MatchStatus.COMPLETED) {
			evaluateMatchPredictions(updatedMatch);
			voidRemainingUnbowledPredictions(matchId, "Match completed");
		}
	}

	/**
	 * Evaluates all pending match-level predictions for a completed match and atomically awards points.
	 */
	public void evaluateMatchPredictions(Match match) {
		if (match == null || match.getStatus() != MatchStatus.COMPLETED) {
			return;
		}
		List<Prediction> pending = predictionRepository.findByMatchIdAndEvaluatedFalse(match.getId())
				.stream()
				.filter(p -> p.getCategory().isMatchLevel())
				.toList();
		if (pending.isEmpty()) {
			return;
		}

		List<Ball> balls = ballRepository.findByMatchIdOrderBySequenceNumberAsc(match.getId());
		MatchOutcomeSummary summary = summarizeMatchOutcome(match, balls);

		for (Prediction prediction : pending) {
			EvaluationOutcome outcome = evaluateSingleMatchPrediction(prediction, summary);
			applyEvaluationOutcome(prediction, outcome);
		}
	}

	/**
	 * Voids all pending predictions when a match is cancelled or abandoned.
	 */
	public void voidMatchPredictions(Match match) {
		if (match == null || match.getStatus() != MatchStatus.CANCELLED) {
			return;
		}
		voidRemainingUnbowledPredictions(match.getId(), "Match cancelled");
	}

	private void evaluateNextBallPredictions(String matchId, Ball savedBall) {
		List<Prediction> pending = predictionRepository
				.findByMatchIdAndEvaluatedFalseAndTargetSequenceNumber(
						matchId, savedBall.getSequenceNumber());
		if (pending.isEmpty()) {
			return;
		}

		int actualRuns = savedBall.getRunsScored() + savedBall.getExtras();
		boolean isWicket = savedBall.isWicket();
		boolean isBoundary = savedBall.getRunsScored() == 4 || savedBall.getRunsScored() == 6;
		boolean isSix = savedBall.getRunsScored() == 6;

		for (Prediction prediction : pending) {
			EvaluationOutcome outcome = switch (prediction.getCategory()) {
				case NEXT_BALL_RUNS -> {
					int predictedRuns = Integer.parseInt(prediction.getPredictedValue());
					boolean won = predictedRuns == actualRuns;
					yield new EvaluationOutcome(
							won ? PredictionStatus.WON : PredictionStatus.LOST,
							won ? pointsConfig.getNextBallRuns() : 0,
							actualRuns + " runs");
				}
				case NEXT_BALL_WICKET -> {
					boolean predictedYes = "YES".equalsIgnoreCase(prediction.getPredictedValue());
					boolean won = predictedYes == isWicket;
					yield new EvaluationOutcome(
							won ? PredictionStatus.WON : PredictionStatus.LOST,
							won ? pointsConfig.getNextBallWicket() : 0,
							isWicket ? "Wicket" : "No wicket");
				}
				case NEXT_BALL_BOUNDARY -> {
					boolean predictedYes = "YES".equalsIgnoreCase(prediction.getPredictedValue());
					boolean won = predictedYes == isBoundary;
					yield new EvaluationOutcome(
							won ? PredictionStatus.WON : PredictionStatus.LOST,
							won ? pointsConfig.getNextBallBoundary() : 0,
							isBoundary ? "Boundary (" + savedBall.getRunsScored() + ")" : "No boundary");
				}
				case NEXT_BALL_SIX -> {
					boolean predictedYes = "YES".equalsIgnoreCase(prediction.getPredictedValue());
					boolean won = predictedYes == isSix;
					yield new EvaluationOutcome(
							won ? PredictionStatus.WON : PredictionStatus.LOST,
							won ? pointsConfig.getNextBallSix() : 0,
							isSix ? "Six" : "No six");
				}
				default -> null;
			};
			if (outcome != null) {
				applyEvaluationOutcome(prediction, outcome);
			}
		}
	}

	private void evaluateNextOverPredictions(
			String matchId, int innings, int overNumber, List<Ball> overBalls) {
		List<Prediction> pending = predictionRepository
				.findByMatchIdAndEvaluatedFalseAndTargetInningsAndTargetOverNumber(
						matchId, innings, overNumber);
		if (pending.isEmpty()) {
			return;
		}

		int totalRuns = overBalls.stream().mapToInt(b -> b.getRunsScored() + b.getExtras()).sum();
		int totalExtras = overBalls.stream().mapToInt(Ball::getExtras).sum();
		boolean hasSix = overBalls.stream().anyMatch(b -> b.getRunsScored() == 6);
		boolean hasFour = overBalls.stream().anyMatch(b -> b.getRunsScored() == 4);
		int wickets = (int) overBalls.stream().filter(Ball::isWicket).count();
		String wicketBucket = wickets >= 2 ? "2+" : String.valueOf(wickets);

		for (Prediction prediction : pending) {
			EvaluationOutcome outcome = switch (prediction.getCategory()) {
				case NEXT_OVER_RUNS -> evaluateNumericOrRange(
						prediction.getPredictedValue(),
						totalRuns,
						pointsConfig.getNextOverRunsExact(),
						pointsConfig.getNextOverRunsRange(),
						totalRuns + " runs");
				case NEXT_OVER_EXTRAS -> evaluateNumericOrRange(
						prediction.getPredictedValue(),
						totalExtras,
						pointsConfig.getNextOverExtrasExact(),
						pointsConfig.getNextOverExtrasRange(),
						totalExtras + " extras");
				case NEXT_OVER_SIX -> evaluateYesNo(
						prediction.getPredictedValue(),
						hasSix,
						pointsConfig.getNextOverSix(),
						hasSix ? "Six scored" : "No six");
				case NEXT_OVER_FOUR -> evaluateYesNo(
						prediction.getPredictedValue(),
						hasFour,
						pointsConfig.getNextOverFour(),
						hasFour ? "Four scored" : "No four");
				case NEXT_OVER_WICKET -> evaluateYesNo(
						prediction.getPredictedValue(),
						wickets > 0,
						pointsConfig.getNextOverWicket(),
						wickets > 0 ? wickets + " wicket(s)" : "No wicket");
				case NEXT_OVER_WICKET_COUNT -> {
					boolean won = wicketBucket.equalsIgnoreCase(prediction.getPredictedValue());
					yield new EvaluationOutcome(
							won ? PredictionStatus.WON : PredictionStatus.LOST,
							won ? pointsConfig.getNextOverWicketCount() : 0,
							wickets + " wicket(s)");
				}
				default -> null;
			};
			if (outcome != null) {
				applyEvaluationOutcome(prediction, outcome);
			}
		}
	}

	private void evaluatePowerplayPredictions(Match match, int innings) {
		List<Prediction> pending = predictionRepository
				.findByMatchIdAndEvaluatedFalseAndTargetInnings(match.getId(), innings)
				.stream()
				.filter(p -> p.getCategory() == PredictionCategory.INNINGS_POWERPLAY_RUNS)
				.toList();
		if (pending.isEmpty()) {
			return;
		}

		int powerplayOvers = powerplayOversFor(match.getMatchType());
		List<Ball> inningsBalls = ballRepository
				.findByMatchIdAndInningsOrderBySequenceNumberAsc(match.getId(), innings);
		int ppRuns = inningsBalls.stream()
				.filter(b -> b.getOverNumber() < powerplayOvers)
				.mapToInt(b -> b.getRunsScored() + b.getExtras())
				.sum();

		for (Prediction prediction : pending) {
			EvaluationOutcome outcome = evaluateInningsRuns(
					prediction.getPredictedValue(),
					ppRuns,
					pointsConfig.getInningsPowerplayRunsExact(),
					pointsConfig.getInningsPowerplayRunsClose(),
					5,
					ppRuns + " runs");
			applyEvaluationOutcome(prediction, outcome);
		}
	}

	private void evaluateInningsTotalPredictions(Match match, int innings) {
		List<Prediction> pending = predictionRepository
				.findByMatchIdAndEvaluatedFalseAndTargetInnings(match.getId(), innings)
				.stream()
				.filter(p -> p.getCategory() == PredictionCategory.INNINGS_TOTAL_RUNS
						|| p.getCategory() == PredictionCategory.INNINGS_TOTAL_WICKETS)
				.toList();
		if (pending.isEmpty()) {
			return;
		}

		List<Ball> inningsBalls = ballRepository
				.findByMatchIdAndInningsOrderBySequenceNumberAsc(match.getId(), innings);
		int totalRuns = inningsBalls.stream().mapToInt(b -> b.getRunsScored() + b.getExtras()).sum();
		int totalWickets = (int) inningsBalls.stream().filter(Ball::isWicket).count();

		for (Prediction prediction : pending) {
			EvaluationOutcome outcome = switch (prediction.getCategory()) {
				case INNINGS_TOTAL_RUNS -> evaluateInningsRuns(
						prediction.getPredictedValue(),
						totalRuns,
						pointsConfig.getInningsTotalRunsExact(),
						pointsConfig.getInningsTotalRunsClose(),
						10,
						totalRuns + " runs");
				case INNINGS_TOTAL_WICKETS -> {
					int predictedWickets = Integer.parseInt(prediction.getPredictedValue());
					boolean won = predictedWickets == totalWickets;
					yield new EvaluationOutcome(
							won ? PredictionStatus.WON : PredictionStatus.LOST,
							won ? pointsConfig.getInningsTotalWickets() : 0,
							totalWickets + " wickets");
				}
				default -> null;
			};
			if (outcome != null) {
				applyEvaluationOutcome(prediction, outcome);
			}
		}
	}

	private void voidIncompleteOverPredictionsForInnings(String matchId, int innings) {
		List<Prediction> pending = predictionRepository
				.findByMatchIdAndEvaluatedFalseAndTargetInnings(matchId, innings)
				.stream()
				.filter(p -> p.getCategory().isNextOver())
				.toList();
		EvaluationOutcome voidOutcome = new EvaluationOutcome(
				PredictionStatus.VOID, 0, "Incomplete or unbowled over");
		for (Prediction prediction : pending) {
			applyEvaluationOutcome(prediction, voidOutcome);
		}
	}

	private void voidRemainingUnbowledPredictions(String matchId, String reason) {
		List<Prediction> pending = predictionRepository.findByMatchIdAndEvaluatedFalse(matchId);
		EvaluationOutcome voidOutcome = new EvaluationOutcome(PredictionStatus.VOID, 0, reason);
		for (Prediction prediction : pending) {
			applyEvaluationOutcome(prediction, voidOutcome);
		}
	}

	private void applyEvaluationOutcome(Prediction prediction, EvaluationOutcome outcome) {
		Prediction transitioned = markEvaluatedAtomically(prediction.getId(), outcome);
		if (transitioned != null && outcome.points() > 0) {
			Update userUpdate = new Update()
					.inc("predictionPoints", outcome.points())
					.inc("correctPredictions", 1);
			mongoOperations.updateFirst(
					Query.query(Criteria.where("_id").is(prediction.getUserId())),
					userUpdate,
					User.class);
		}
	}

	private Prediction markEvaluatedAtomically(String predictionId, EvaluationOutcome outcome) {
		Query query = Query.query(
				Criteria.where("_id").is(predictionId).and("evaluated").is(false));
		Update update = new Update()
				.set("evaluated", true)
				.set("status", outcome.status())
				.set("pointsAwarded", outcome.points())
				.set("actualOutcome", outcome.actualOutcome())
				.set("evaluatedAt", Instant.now());
		return mongoOperations.findAndModify(
				query,
				update,
				FindAndModifyOptions.options().returnNew(true),
				Prediction.class);
	}

	private TargetCoordinates resolveAndValidateTarget(
			Match match, PredictionCategory category, SubmitPredictionRequest request) {
		if (category.isMatchLevel()) {
			if (isMatchLevelLocked(match)) {
				throw new ResourceConflictException("Match predictions are locked for this match");
			}
			return new TargetCoordinates(null, null, null);
		}

		if (!isActiveForLivePredictions(match)) {
			throw new ResourceConflictException("Predictions are locked for this match");
		}

		if (category.isNextBall()) {
			long openSeq = computeNextSequenceNumber(match.getId());
			Long requestedSeq = request.targetSequenceNumber();
			if (requestedSeq != null) {
				if (requestedSeq < openSeq) {
					throw new ResourceConflictException(
							"Predictions for delivery #" + requestedSeq + " are already locked");
				}
				if (requestedSeq > openSeq) {
					throw new InvalidMatchConfigurationException(
							"You can only predict the immediate next delivery (#" + openSeq + ")");
				}
			}
			return new TargetCoordinates(match.getCurrentInnings(), null, openSeq);
		}

		if (category.isNextOver()) {
			OverTarget openOver = computeNextPredictableOver(match);
			if (openOver == null) {
				throw new ResourceConflictException("No upcoming overs available for prediction");
			}
			Integer reqInnings = request.targetInnings();
			if (reqInnings != null && reqInnings != openOver.innings()) {
				throw new ResourceConflictException(
						"Next-over predictions are only open for innings " + openOver.innings());
			}
			Integer reqOver = request.targetOverNumber();
			if (reqOver != null) {
				if (reqOver < openOver.overNumber()) {
					throw new ResourceConflictException(
							"Predictions for over " + (reqOver + 1) + " are locked");
				}
				if (reqOver > openOver.overNumber()) {
					throw new InvalidMatchConfigurationException(
							"You can only predict the immediate next over (Over "
									+ (openOver.overNumber() + 1) + ")");
				}
			}
			return new TargetCoordinates(openOver.innings(), openOver.overNumber(), null);
		}

		// Innings-level prediction
		Integer openInnings = computeNextPredictableInnings(match);
		if (openInnings == null) {
			throw new ResourceConflictException(
					"Innings predictions are locked once the innings has started");
		}
		Integer reqInnings = request.targetInnings();
		if (reqInnings != null) {
			if (reqInnings < openInnings) {
				throw new ResourceConflictException(
						"Predictions for innings " + reqInnings + " are locked");
			}
			if (!reqInnings.equals(openInnings)) {
				throw new InvalidMatchConfigurationException(
						"You can only predict innings " + openInnings);
			}
		}
		return new TargetCoordinates(openInnings, null, null);
	}

	private long computeNextSequenceNumber(String matchId) {
		return ballRepository.findTopByMatchIdOrderBySequenceNumberDesc(matchId)
				.map(last -> last.getSequenceNumber() + 1)
				.orElse(1L);
	}

	private OverTarget computeNextPredictableOver(Match match) {
		int innings = match.getCurrentInnings();
		double currentOvers = (innings % 2 == 1) ? match.getTeamAOvers() : match.getTeamBOvers();
		int totalLegalBalls = toTotalLegalBalls(currentOvers);
		int currentOver = totalLegalBalls / 6;

		boolean overStarted = !ballRepository
				.findByMatchIdAndInningsAndOverNumberOrderBySequenceNumberAsc(
						match.getId(), innings, currentOver)
				.isEmpty();
		int candidateOver = overStarted ? currentOver + 1 : currentOver;

		int maxOvers = maxOversFor(match.getMatchType());
		if (maxOvers > 0 && candidateOver >= maxOvers) {
			return null;
		}
		return new OverTarget(innings, candidateOver);
	}

	private Integer computeNextPredictableInnings(Match match) {
		int currentInnings = match.getCurrentInnings();
		List<Ball> currentBalls = ballRepository
				.findByMatchIdAndInningsOrderBySequenceNumberAsc(match.getId(), currentInnings);
		if (currentBalls.isEmpty()) {
			return currentInnings;
		}
		if (match.getMatchType() == MatchType.TEST) {
			return currentInnings < 4 ? currentInnings + 1 : null;
		}
		return currentInnings == 1 ? 2 : null;
	}

	private String validateAndNormalizePrediction(
			Match match, PredictionCategory category, String rawValue) {
		String trimmed = rawValue == null ? "" : rawValue.trim();
		if (trimmed.isEmpty()) {
			throw new InvalidMatchConfigurationException("Predicted value is required");
		}

		return switch (category) {
			case MATCH_WINNER -> {
				if (trimmed.equalsIgnoreCase(match.getTeamA())) {
					yield match.getTeamA();
				}
				if (trimmed.equalsIgnoreCase(match.getTeamB())) {
					yield match.getTeamB();
				}
				throw new InvalidMatchConfigurationException(
						"Predicted match winner must be either "
								+ match.getTeamA() + " or " + match.getTeamB());
			}
			case TOP_BATSMAN, HIGHEST_WICKET_TAKER -> {
				Map<String, String> validPlayers = resolveValidPlayers(match);
				if (!validPlayers.isEmpty()) {
					String canonical = validPlayers.get(trimmed.toLowerCase(Locale.ROOT));
					if (canonical == null) {
						throw new InvalidMatchConfigurationException(
								"Player '" + trimmed + "' is not part of this match");
					}
					yield canonical;
				}
				if (trimmed.length() < 2) {
					throw new InvalidMatchConfigurationException(
							"Player name must be at least 2 characters");
				}
				yield trimmed;
			}
			case TOTAL_MATCH_RUNS -> validateIntegerString(trimmed, 0, 5000, "Total match runs");
			case NEXT_BALL_RUNS -> validateIntegerString(trimmed, 0, 10, "Next ball runs");
			case NEXT_BALL_WICKET, NEXT_BALL_BOUNDARY, NEXT_BALL_SIX,
					NEXT_OVER_SIX, NEXT_OVER_FOUR, NEXT_OVER_WICKET ->
					validateYesNo(trimmed);
			case NEXT_OVER_WICKET_COUNT -> {
				if ("0".equals(trimmed) || "1".equals(trimmed) || "2+".equals(trimmed)) {
					yield trimmed;
				}
				throw new InvalidMatchConfigurationException(
						"Wicket count must be 0, 1, or 2+");
			}
			case NEXT_OVER_RUNS -> validateIntegerOrRange(trimmed, 0, 60, "Next over runs");
			case NEXT_OVER_EXTRAS -> validateIntegerOrRange(trimmed, 0, 30, "Next over extras");
			case INNINGS_POWERPLAY_RUNS -> validateIntegerOrRange(trimmed, 0, 300, "Powerplay runs");
			case INNINGS_TOTAL_RUNS -> validateIntegerOrRange(trimmed, 0, 1000, "Innings total runs");
			case INNINGS_TOTAL_WICKETS -> validateIntegerString(trimmed, 0, 10, "Innings wickets");
		};
	}

	private static String validateYesNo(String value) {
		if ("YES".equalsIgnoreCase(value)) {
			return "YES";
		}
		if ("NO".equalsIgnoreCase(value)) {
			return "NO";
		}
		throw new InvalidMatchConfigurationException("Prediction value must be YES or NO");
	}

	private static String validateIntegerString(String value, int min, int max, String label) {
		int parsed;
		try {
			parsed = Integer.parseInt(value);
		} catch (NumberFormatException ex) {
			throw new InvalidMatchConfigurationException(label + " must be a valid integer");
		}
		if (parsed < min || parsed > max) {
			throw new InvalidMatchConfigurationException(
					label + " must be between " + min + " and " + max);
		}
		return String.valueOf(parsed);
	}

	private static String validateIntegerOrRange(String value, int min, int max, String label) {
		Matcher rangeMatcher = RANGE_PATTERN.matcher(value);
		if (rangeMatcher.matches()) {
			int low = Integer.parseInt(rangeMatcher.group(1));
			int high = Integer.parseInt(rangeMatcher.group(2));
			if (low < min || high > max || low > high) {
				throw new InvalidMatchConfigurationException(label + " range is invalid");
			}
			return low + "-" + high;
		}
		Matcher plusMatcher = PLUS_PATTERN.matcher(value);
		if (plusMatcher.matches()) {
			int floor = Integer.parseInt(plusMatcher.group(1));
			if (floor < min || floor > max) {
				throw new InvalidMatchConfigurationException(label + " threshold is invalid");
			}
			return floor + "+";
		}
		return validateIntegerString(value, min, max, label);
	}

	private static EvaluationOutcome evaluateYesNo(
			String predictedValue, boolean actualBool, int points, String actualLabel) {
		boolean predictedYes = "YES".equalsIgnoreCase(predictedValue);
		boolean won = predictedYes == actualBool;
		return new EvaluationOutcome(
				won ? PredictionStatus.WON : PredictionStatus.LOST,
				won ? points : 0,
				actualLabel);
	}

	private static EvaluationOutcome evaluateNumericOrRange(
			String predicted, int actual, int exactPoints, int rangePoints, String actualLabel) {
		Matcher rangeMatcher = RANGE_PATTERN.matcher(predicted);
		if (rangeMatcher.matches()) {
			int low = Integer.parseInt(rangeMatcher.group(1));
			int high = Integer.parseInt(rangeMatcher.group(2));
			boolean hit = actual >= low && actual <= high;
			return new EvaluationOutcome(
					hit ? PredictionStatus.PARTIAL : PredictionStatus.LOST,
					hit ? rangePoints : 0,
					actualLabel);
		}
		Matcher plusMatcher = PLUS_PATTERN.matcher(predicted);
		if (plusMatcher.matches()) {
			int floor = Integer.parseInt(plusMatcher.group(1));
			boolean hit = actual >= floor;
			return new EvaluationOutcome(
					hit ? PredictionStatus.PARTIAL : PredictionStatus.LOST,
					hit ? rangePoints : 0,
					actualLabel);
		}
		int exact = Integer.parseInt(predicted);
		boolean won = exact == actual;
		return new EvaluationOutcome(
				won ? PredictionStatus.WON : PredictionStatus.LOST,
				won ? exactPoints : 0,
				actualLabel);
	}

	private static EvaluationOutcome evaluateInningsRuns(
			String predicted,
			int actual,
			int exactPoints,
			int closePoints,
			int tolerance,
			String actualLabel) {
		if (RANGE_PATTERN.matcher(predicted).matches() || PLUS_PATTERN.matcher(predicted).matches()) {
			return evaluateNumericOrRange(predicted, actual, exactPoints, closePoints, actualLabel);
		}
		int exact = Integer.parseInt(predicted);
		int diff = Math.abs(exact - actual);
		if (diff == 0) {
			return new EvaluationOutcome(PredictionStatus.WON, exactPoints, actualLabel);
		}
		if (diff <= tolerance) {
			return new EvaluationOutcome(PredictionStatus.PARTIAL, closePoints, actualLabel);
		}
		return new EvaluationOutcome(PredictionStatus.LOST, 0, actualLabel);
	}

	private Map<String, Integer> buildPointsMap() {
		Map<String, Integer> map = new LinkedHashMap<>();
		map.put("MATCH_WINNER", pointsConfig.getMatchWinner());
		map.put("TOP_BATSMAN", pointsConfig.getTopBatsman());
		map.put("HIGHEST_WICKET_TAKER", pointsConfig.getHighestWicketTaker());
		map.put("TOTAL_MATCH_RUNS", pointsConfig.getTotalMatchRunsExact());
		map.put("NEXT_BALL_RUNS", pointsConfig.getNextBallRuns());
		map.put("NEXT_BALL_WICKET", pointsConfig.getNextBallWicket());
		map.put("NEXT_BALL_BOUNDARY", pointsConfig.getNextBallBoundary());
		map.put("NEXT_BALL_SIX", pointsConfig.getNextBallSix());
		map.put("NEXT_OVER_RUNS_EXACT", pointsConfig.getNextOverRunsExact());
		map.put("NEXT_OVER_RUNS_RANGE", pointsConfig.getNextOverRunsRange());
		map.put("NEXT_OVER_SIX", pointsConfig.getNextOverSix());
		map.put("NEXT_OVER_FOUR", pointsConfig.getNextOverFour());
		map.put("NEXT_OVER_WICKET", pointsConfig.getNextOverWicket());
		map.put("NEXT_OVER_WICKET_COUNT", pointsConfig.getNextOverWicketCount());
		map.put("NEXT_OVER_EXTRAS_EXACT", pointsConfig.getNextOverExtrasExact());
		map.put("NEXT_OVER_EXTRAS_RANGE", pointsConfig.getNextOverExtrasRange());
		map.put("INNINGS_POWERPLAY_RUNS_EXACT", pointsConfig.getInningsPowerplayRunsExact());
		map.put("INNINGS_POWERPLAY_RUNS_CLOSE", pointsConfig.getInningsPowerplayRunsClose());
		map.put("INNINGS_TOTAL_RUNS_EXACT", pointsConfig.getInningsTotalRunsExact());
		map.put("INNINGS_TOTAL_RUNS_CLOSE", pointsConfig.getInningsTotalRunsClose());
		map.put("INNINGS_TOTAL_WICKETS", pointsConfig.getInningsTotalWickets());
		return map;
	}

	private Map<String, String> resolveValidPlayers(Match match) {
		Map<String, String> players = new LinkedHashMap<>();
		addPlayers(players, match.getTeamAPlayers());
		addPlayers(players, match.getTeamBPlayers());
		addBuiltInSquad(players, match.getTeamA());
		addBuiltInSquad(players, match.getTeamB());
		addSinglePlayer(players, match.getCurrentStriker());
		addSinglePlayer(players, match.getCurrentNonStriker());
		addSinglePlayer(players, match.getCurrentBowler());

		List<Ball> balls = ballRepository.findByMatchIdOrderBySequenceNumberAsc(match.getId());
		for (Ball ball : balls) {
			addSinglePlayer(players, ball.getBatsman());
			addSinglePlayer(players, ball.getNonStriker());
			addSinglePlayer(players, ball.getBowler());
		}
		return players;
	}

	private static void addBuiltInSquad(Map<String, String> players, String teamName) {
		if (teamName == null) {
			return;
		}
		List<String> squad = BUILT_IN_SQUADS.get(teamName.trim().toLowerCase(Locale.ROOT));
		if (squad != null) {
			addPlayers(players, squad);
		}
	}

	private static void addPlayers(Map<String, String> players, List<String> names) {
		if (names == null) {
			return;
		}
		for (String name : names) {
			addSinglePlayer(players, name);
		}
	}

	private static void addSinglePlayer(Map<String, String> players, String name) {
		if (name == null || name.isBlank()) {
			return;
		}
		String trimmed = name.trim();
		players.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
	}

	private static boolean isMatchLevelLocked(Match match) {
		if (match.getStatus() != MatchStatus.UPCOMING) {
			return true;
		}
		return match.getPredictionDeadline() != null
				&& Instant.now().isAfter(match.getPredictionDeadline());
	}

	private static boolean isActiveForLivePredictions(Match match) {
		return match.getStatus() == MatchStatus.UPCOMING
				|| match.getStatus() == MatchStatus.LIVE;
	}

	private static boolean isLegalBall(Ball ball) {
		return ball.getExtraType() != ExtraType.WIDE && ball.getExtraType() != ExtraType.NO_BALL;
	}

	private static int toTotalLegalBalls(double overs) {
		int completedOvers = (int) overs;
		int balls = (int) Math.round((overs - completedOvers) * 10);
		return (completedOvers * 6) + balls;
	}

	private static int maxOversFor(MatchType matchType) {
		if (matchType == MatchType.T20) {
			return 20;
		}
		if (matchType == MatchType.ODI) {
			return 50;
		}
		return -1;
	}

	private static int powerplayOversFor(MatchType matchType) {
		return matchType == MatchType.T20 ? 6 : 10;
	}

	private Match findMatchOrThrow(String matchId) {
		return matchRepository.findById(matchId)
				.orElseThrow(() -> new MatchNotFoundException("Match not found with id: " + matchId));
	}

	private User findUserByEmailOrThrow(String email) {
		if (email == null || email.isBlank()) {
			throw new InvalidMatchConfigurationException("Authenticated user email is required");
		}
		return userRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT))
				.orElseThrow(() -> new InvalidMatchConfigurationException("User account not found"));
	}

	private static MatchOutcomeSummary summarizeMatchOutcome(Match match, List<Ball> balls) {
		String winningTeam = null;
		if (match.getTeamAScore() > match.getTeamBScore()) {
			winningTeam = match.getTeamA();
		} else if (match.getTeamBScore() > match.getTeamAScore()) {
			winningTeam = match.getTeamB();
		}

		Map<String, Integer> battingRuns = new LinkedHashMap<>();
		Map<String, String> canonicalNames = new LinkedHashMap<>();
		Map<String, Integer> bowlerWickets = new LinkedHashMap<>();

		for (Ball ball : balls) {
			if (ball.getBatsman() != null && !ball.getBatsman().isBlank()) {
				String key = ball.getBatsman().trim().toLowerCase(Locale.ROOT);
				canonicalNames.putIfAbsent(key, ball.getBatsman().trim());
				battingRuns.merge(key, ball.getRunsScored(), Integer::sum);
			}
			if (ball.isWicket()
					&& !"RUN_OUT".equalsIgnoreCase(ball.getWicketType())
					&& ball.getBowler() != null
					&& !ball.getBowler().isBlank()) {
				String key = ball.getBowler().trim().toLowerCase(Locale.ROOT);
				canonicalNames.putIfAbsent(key, ball.getBowler().trim());
				bowlerWickets.merge(key, 1, Integer::sum);
			}
		}

		int maxRuns = battingRuns.values().stream().mapToInt(Integer::intValue).max().orElse(0);
		Set<String> topBatsmenKeys = maxRuns > 0
				? battingRuns.entrySet().stream()
						.filter(e -> e.getValue() == maxRuns)
						.map(Map.Entry::getKey)
						.collect(java.util.stream.Collectors.toSet())
				: Set.of();
		String topBatsmenLabel = topBatsmenKeys.isEmpty()
				? "No runs recorded"
				: topBatsmenKeys.stream().map(canonicalNames::get).collect(java.util.stream.Collectors.joining(", "))
						+ " (" + maxRuns + " runs)";

		int maxWickets = bowlerWickets.values().stream().mapToInt(Integer::intValue).max().orElse(0);
		Set<String> topBowlerKeys = maxWickets > 0
				? bowlerWickets.entrySet().stream()
						.filter(e -> e.getValue() == maxWickets)
						.map(Map.Entry::getKey)
						.collect(java.util.stream.Collectors.toSet())
				: Set.of();
		String topBowlersLabel = topBowlerKeys.isEmpty()
				? "No bowler wickets recorded"
				: topBowlerKeys.stream().map(canonicalNames::get).collect(java.util.stream.Collectors.joining(", "))
						+ " (" + maxWickets + " wkts)";

		int totalMatchRuns = match.getTeamAScore() + match.getTeamBScore();
		return new MatchOutcomeSummary(
				winningTeam,
				topBatsmenKeys,
				topBatsmenLabel,
				topBowlerKeys,
				topBowlersLabel,
				totalMatchRuns);
	}

	private EvaluationOutcome evaluateSingleMatchPrediction(
			Prediction prediction, MatchOutcomeSummary summary) {
		String predicted = prediction.getPredictedValue();
		return switch (prediction.getCategory()) {
			case MATCH_WINNER -> {
				if (summary.winningTeam() == null) {
					yield new EvaluationOutcome(PredictionStatus.VOID, 0, "Match Tied");
				}
				boolean won = predicted.equalsIgnoreCase(summary.winningTeam());
				yield new EvaluationOutcome(
						won ? PredictionStatus.WON : PredictionStatus.LOST,
						won ? pointsConfig.getMatchWinner() : 0,
						summary.winningTeam());
			}
			case TOP_BATSMAN -> {
				if (summary.topBatsmenKeys().isEmpty()) {
					yield new EvaluationOutcome(
							PredictionStatus.VOID, 0, summary.topBatsmenLabel());
				}
				boolean won = summary.topBatsmenKeys()
						.contains(predicted.toLowerCase(Locale.ROOT));
				yield new EvaluationOutcome(
						won ? PredictionStatus.WON : PredictionStatus.LOST,
						won ? pointsConfig.getTopBatsman() : 0,
						summary.topBatsmenLabel());
			}
			case HIGHEST_WICKET_TAKER -> {
				if (summary.topBowlerKeys().isEmpty()) {
					yield new EvaluationOutcome(
							PredictionStatus.VOID, 0, summary.topBowlersLabel());
				}
				boolean won = summary.topBowlerKeys()
						.contains(predicted.toLowerCase(Locale.ROOT));
				yield new EvaluationOutcome(
						won ? PredictionStatus.WON : PredictionStatus.LOST,
						won ? pointsConfig.getHighestWicketTaker() : 0,
						summary.topBowlersLabel());
			}
			case TOTAL_MATCH_RUNS -> {
				int predictedRuns = Integer.parseInt(predicted);
				int diff = Math.abs(predictedRuns - summary.totalMatchRuns());
				String actual = summary.totalMatchRuns() + " runs";
				if (diff == 0) {
					yield new EvaluationOutcome(
							PredictionStatus.WON, pointsConfig.getTotalMatchRunsExact(), actual);
				}
				if (diff <= 10) {
					yield new EvaluationOutcome(
							PredictionStatus.PARTIAL, pointsConfig.getTotalMatchRunsClose10(), actual);
				}
				if (diff <= 25) {
					yield new EvaluationOutcome(
							PredictionStatus.PARTIAL, pointsConfig.getTotalMatchRunsClose25(), actual);
				}
				yield new EvaluationOutcome(PredictionStatus.LOST, 0, actual);
			}
			default -> new EvaluationOutcome(PredictionStatus.VOID, 0, "Unsupported");
		};
	}

	private record TargetCoordinates(
			Integer innings,
			Integer overNumber,
			Long sequenceNumber) {
	}

	private record OverTarget(int innings, int overNumber) {
	}

	private record MatchOutcomeSummary(
			String winningTeam,
			Set<String> topBatsmenKeys,
			String topBatsmenLabel,
			Set<String> topBowlerKeys,
			String topBowlersLabel,
			int totalMatchRuns) {
	}

	private record EvaluationOutcome(
			PredictionStatus status,
			int points,
			String actualOutcome) {
	}
}
