package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.MatchUpdateEvent;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.exception.InvalidDeliveryException;
import com.krikbuzz.backend.exception.MatchCompletedException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.websocket.MatchUpdatePublisher;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

/**
 * Service responsible for processing ball-by-ball deliveries and atomically updating match scores.
 */
@Service
public class ScoringService {

	private static final Set<Integer> VALID_BAT_RUNS = Set.of(0, 1, 2, 3, 4, 6);
	private static final int MAX_WICKETS = 10;

	private final MatchRepository matchRepository;
	private final BallRepository ballRepository;
	private final MongoOperations mongoOperations;
	private final MatchUpdatePublisher matchUpdatePublisher;
	private final LiveCommentaryService liveCommentaryService;
	private final PredictionService predictionService;
	private final InningsSummaryService inningsSummaryService;
	private final ConcurrentHashMap<String, ReentrantLock> matchLocks = new ConcurrentHashMap<>();

	public ScoringService(
			MatchRepository matchRepository,
			BallRepository ballRepository,
			MongoOperations mongoOperations,
			MatchUpdatePublisher matchUpdatePublisher,
			LiveCommentaryService liveCommentaryService,
			PredictionService predictionService,
			InningsSummaryService inningsSummaryService) {
		this.matchRepository = matchRepository;
		this.ballRepository = ballRepository;
		this.mongoOperations = mongoOperations;
		this.matchUpdatePublisher = matchUpdatePublisher;
		this.liveCommentaryService = liveCommentaryService;
		this.predictionService = predictionService;
		this.inningsSummaryService = inningsSummaryService;
	}

	/**
	 * Records a single delivery for a match, assigns the next monotonic sequence number,
	 * saves the {@link Ball} document, and atomically updates the {@link Match} score, wickets, and overs.
	 *
	 * @param matchId target match identifier
	 * @param request delivery details
	 * @return persisted delivery DTO
	 */
	public BallResponse recordDelivery(String matchId, RecordDeliveryRequest request) {
		if (matchId == null || matchId.isBlank()) {
			throw new InvalidDeliveryException("Match ID is required");
		}
		validateDeliveryRequest(request);

		ReentrantLock lock = matchLocks.computeIfAbsent(matchId, id -> new ReentrantLock());
		lock.lock();
		try {
			Match match = matchRepository.findById(matchId)
					.orElseThrow(() -> new MatchNotFoundException("Match not found with id: " + matchId));

			if (match.getStatus() == MatchStatus.COMPLETED || match.getStatus() == MatchStatus.CANCELLED) {
				throw new MatchCompletedException("Cannot record delivery for a completed or cancelled match");
			}

			boolean battingTeamA = match.getCurrentInnings() % 2 == 1;
			int currentWickets = battingTeamA ? match.getTeamAWickets() : match.getTeamBWickets();
			double currentOvers = battingTeamA ? match.getTeamAOvers() : match.getTeamBOvers();

			if (request.isWicket() && currentWickets >= MAX_WICKETS) {
				throw new InvalidDeliveryException("All 10 wickets have already fallen in this innings");
			}

			boolean legalDelivery = isLegalDelivery(request.extraType());
			int totalLegalBalls = toTotalLegalBalls(currentOvers);

			String bowler = request.bowler().trim();
			boolean startingNewOver = (totalLegalBalls % 6 == 0) && match.getCurrentBowler() == null;
			if (startingNewOver
					&& match.getLastCompletedOverBowler() != null
					&& bowler.equalsIgnoreCase(match.getLastCompletedOverBowler())) {
				throw new InvalidDeliveryException("The same bowler cannot bowl consecutive overs");
			}

			int overNumber;
			int ballNumber;
			double updatedOvers;
			if (legalDelivery) {
				totalLegalBalls += 1;
				overNumber = (totalLegalBalls - 1) / 6;
				ballNumber = ((totalLegalBalls - 1) % 6) + 1;
				updatedOvers = toOversNotation(totalLegalBalls);
			} else {
				overNumber = totalLegalBalls / 6;
				ballNumber = (totalLegalBalls % 6) + 1;
				updatedOvers = currentOvers;
			}

			String striker = request.batsman().trim();
			String nonStriker = resolveNonStriker(request.nonStriker(), match.getCurrentNonStriker());
			if (nonStriker != null && nonStriker.equalsIgnoreCase(striker)) {
				throw new InvalidDeliveryException("Striker and non-striker must be different");
			}

			String dismissedBatsman = null;
			if (request.isWicket()) {
				dismissedBatsman = resolveDismissedBatsman(request.dismissedBatsman(), striker, nonStriker);
			}

			long nextSequence = ballRepository.findTopByMatchIdOrderBySequenceNumberDesc(matchId)
					.map(last -> last.getSequenceNumber() + 1)
					.orElse(1L);

			Ball ball = new Ball(
					matchId,
					match.getCurrentInnings(),
					overNumber,
					ballNumber,
					nextSequence,
					striker,
					request.bowler());
			ball.setNonStriker(nonStriker);
			ball.setRunsScored(request.runsScored());
			ball.setExtras(request.extras());
			ball.setExtraType(request.extraType());
			ball.setWicket(request.isWicket());
			ball.setWicketType(request.isWicket() ? request.wicketType() : null);
			ball.setDismissedBatsman(dismissedBatsman);
			ball.setCommentary(request.commentary());

			Ball savedBall = ballRepository.save(ball);

			int totalRuns = request.runsScored() + request.extras();
			int wicketIncrement = request.isWicket() ? 1 : 0;

			boolean swapOnRuns = computeRunsForStrikeRotation(request) % 2 == 1;
			boolean overCompleted = legalDelivery && (totalLegalBalls % 6 == 0);
			boolean shouldSwap = swapOnRuns ^ overCompleted;

			String nextStriker;
			String nextNonStriker;
			if (request.isWicket()) {
				String remainingStriker = dismissedBatsman.equalsIgnoreCase(striker) ? null : striker;
				String remainingNonStriker =
						(nonStriker != null && dismissedBatsman.equalsIgnoreCase(nonStriker)) ? null : nonStriker;
				nextStriker = shouldSwap ? remainingNonStriker : remainingStriker;
				nextNonStriker = shouldSwap ? remainingStriker : remainingNonStriker;
			} else {
				nextStriker = shouldSwap ? nonStriker : striker;
				nextNonStriker = shouldSwap ? striker : nonStriker;
			}

			String nextBowler = overCompleted ? null : bowler;
			String nextLastCompletedOverBowler =
					overCompleted ? bowler : match.getLastCompletedOverBowler();

			int updatedScore = (battingTeamA ? match.getTeamAScore() : match.getTeamBScore()) + totalRuns;
			int updatedWickets = currentWickets + wicketIncrement;
			LifecycleOutcome lifecycle = evaluateLifecycle(
					match,
					updatedScore,
					updatedWickets,
					totalLegalBalls,
					nextStriker,
					nextNonStriker,
					nextBowler,
					nextLastCompletedOverBowler);

			Match updatedMatch;
			try {
				updatedMatch = applyAtomicMatchUpdate(
						matchId,
						battingTeamA,
						totalRuns,
						wicketIncrement,
						updatedOvers,
						lifecycle);
				if (updatedMatch == null) {
					throw new MatchCompletedException(
							"Match could not be updated because it is completed or missing");
				}
			} catch (RuntimeException ex) {
				if (savedBall.getId() != null) {
					ballRepository.deleteById(savedBall.getId());
				}
				throw ex;
			}

			BallResponse response = BallResponse.from(savedBall);
			matchUpdatePublisher.publishMatchUpdate(MatchUpdateEvent.from(updatedMatch, response));
			try {
				predictionService.evaluateAfterDelivery(match, updatedMatch, savedBall);
			} catch (RuntimeException ignored) {
				// Prediction evaluation failure must never block or roll back scoring
			}
			if (updatedMatch.getCurrentInnings() > match.getCurrentInnings()
					|| updatedMatch.getStatus() == MatchStatus.COMPLETED) {
				try {
					inningsSummaryService.generateSummaryAsync(updatedMatch, match.getCurrentInnings());
				} catch (RuntimeException ignored) {
					// Innings summary failure must never block or roll back scoring
				}
			}
			try {
				liveCommentaryService.generateCommentaryAsync(updatedMatch, response);
			} catch (RuntimeException ignored) {
				// Live commentary failure must never block or roll back scoring
			}
			return response;
		} finally {
			lock.unlock();
		}
	}

	/**
	 * Retrieves all deliveries for a match ordered by sequence number ascending.
	 *
	 * @param matchId match identifier
	 * @return ordered delivery DTOs
	 */
	public List<BallResponse> getDeliveriesByMatch(String matchId) {
		validateMatchExists(matchId);
		return ballRepository.findByMatchIdOrderBySequenceNumberAsc(matchId)
				.stream()
				.map(BallResponse::from)
				.toList();
	}

	/**
	 * Retrieves all deliveries for a specific innings of a match ordered by sequence number ascending.
	 *
	 * @param matchId match identifier
	 * @param innings innings number (1-4)
	 * @return ordered delivery DTOs
	 */
	public List<BallResponse> getDeliveriesByMatchAndInnings(String matchId, int innings) {
		if (innings < 1 || innings > 4) {
			throw new InvalidDeliveryException("Innings must be between 1 and 4");
		}
		validateMatchExists(matchId);
		return ballRepository.findByMatchIdAndInningsOrderBySequenceNumberAsc(matchId, innings)
				.stream()
				.map(BallResponse::from)
				.toList();
	}

	private void validateMatchExists(String matchId) {
		if (matchId == null || matchId.isBlank()) {
			throw new InvalidDeliveryException("Match ID is required");
		}
		if (!matchRepository.existsById(matchId)) {
			throw new MatchNotFoundException("Match not found with id: " + matchId);
		}
	}

	private Match applyAtomicMatchUpdate(
			String matchId,
			boolean battingTeamA,
			int totalRuns,
			int wicketIncrement,
			double updatedOvers,
			LifecycleOutcome lifecycle) {
		String scoreField = battingTeamA ? "teamAScore" : "teamBScore";
		String wicketsField = battingTeamA ? "teamAWickets" : "teamBWickets";
		String oversField = battingTeamA ? "teamAOvers" : "teamBOvers";

		Query query = Query.query(
				Criteria.where("_id").is(matchId)
						.and("status").nin(MatchStatus.COMPLETED, MatchStatus.CANCELLED));

		Update update = new Update()
				.set("status", lifecycle.status())
				.set("currentInnings", lifecycle.currentInnings())
				.set("targetScore", lifecycle.targetScore())
				.set("result", lifecycle.result())
				.inc(scoreField, totalRuns)
				.inc(wicketsField, wicketIncrement)
				.set(oversField, updatedOvers)
				.set("currentStriker", lifecycle.striker())
				.set("currentNonStriker", lifecycle.nonStriker())
				.set("currentBowler", lifecycle.bowler())
				.set("lastCompletedOverBowler", lifecycle.lastCompletedOverBowler());

		if (lifecycle.resetTeamAOversAndWickets()) {
			update.set("teamAWickets", 0).set("teamAOvers", 0.0);
		}
		if (lifecycle.resetTeamBOversAndWickets()) {
			update.set("teamBWickets", 0).set("teamBOvers", 0.0);
		}

		return mongoOperations.findAndModify(
				query,
				update,
				FindAndModifyOptions.options().returnNew(true),
				Match.class);
	}

	private static LifecycleOutcome evaluateLifecycle(
			Match match,
			int updatedScore,
			int updatedWickets,
			int updatedTotalLegalBalls,
			String nextStriker,
			String nextNonStriker,
			String nextBowler,
			String nextLastCompletedOverBowler) {
		int currentInnings = match.getCurrentInnings();
		boolean allOut = updatedWickets >= MAX_WICKETS;

		if (match.getMatchType() == MatchType.TEST) {
			if (currentInnings < 4 && allOut) {
				int nextInnings = currentInnings + 1;
				Integer target = nextInnings == 4
						? Math.max(1, (match.getTeamAScore() - updatedScore) + 1)
						: match.getTargetScore();
				return new LifecycleOutcome(
						MatchStatus.LIVE,
						nextInnings,
						target,
						null,
						null,
						null,
						null,
						null,
						nextInnings == 3,
						nextInnings == 4);
			}
			if (currentInnings == 4) {
				Integer target = match.getTargetScore() != null
						? match.getTargetScore()
						: (match.getTeamAScore() + 1);
				if (updatedScore >= target) {
					int wicketsRemaining = Math.max(1, MAX_WICKETS - updatedWickets);
					return completedOutcome(4, target,
							formatWicketWin(match.getTeamB(), wicketsRemaining));
				}
				if (allOut) {
					if (updatedScore == match.getTeamAScore()) {
						return completedOutcome(4, target, "Match tied");
					}
					if (updatedScore < match.getTeamAScore()) {
						return completedOutcome(4, target,
								formatRunWin(match.getTeamA(), match.getTeamAScore() - updatedScore));
					}
					return completedOutcome(4, target, "Match drawn");
				}
			}
			return new LifecycleOutcome(
					MatchStatus.LIVE,
					currentInnings,
					match.getTargetScore(),
					null,
					nextStriker,
					nextNonStriker,
					nextBowler,
					nextLastCompletedOverBowler,
					false,
					false);
		}

		// Limited-overs (T20 / ODI)
		int maxOvers = match.getMatchType() == MatchType.T20 ? 20 : 50;
		boolean oversCompleted = updatedTotalLegalBalls >= maxOvers * 6;

		if (currentInnings == 1 && (allOut || oversCompleted)) {
			return new LifecycleOutcome(
					MatchStatus.LIVE,
					2,
					updatedScore + 1,
					null,
					null,
					null,
					null,
					null,
					false,
					false);
		}

		if (currentInnings == 2) {
			int target = match.getTargetScore() != null
					? match.getTargetScore()
					: (match.getTeamAScore() + 1);
			if (updatedScore >= target) {
				int wicketsRemaining = Math.max(1, MAX_WICKETS - updatedWickets);
				return completedOutcome(2, target,
						formatWicketWin(match.getTeamB(), wicketsRemaining));
			}
			if (allOut || oversCompleted) {
				if (updatedScore == match.getTeamAScore()) {
					return completedOutcome(2, target, "Match tied");
				}
				return completedOutcome(2, target,
						formatRunWin(match.getTeamA(), match.getTeamAScore() - updatedScore));
			}
		}

		return new LifecycleOutcome(
				MatchStatus.LIVE,
				currentInnings,
				match.getTargetScore(),
				null,
				nextStriker,
				nextNonStriker,
				nextBowler,
				nextLastCompletedOverBowler,
				false,
				false);
	}

	private static LifecycleOutcome completedOutcome(int innings, Integer target, String result) {
		return new LifecycleOutcome(
				MatchStatus.COMPLETED,
				innings,
				target,
				result,
				null,
				null,
				null,
				null,
				false,
				false);
	}

	private static String formatRunWin(String winner, int margin) {
		return winner + " won by " + margin + (margin == 1 ? " run" : " runs");
	}

	private static String formatWicketWin(String winner, int wicketsRemaining) {
		return winner + " won by " + wicketsRemaining + (wicketsRemaining == 1 ? " wicket" : " wickets");
	}

	private record LifecycleOutcome(
			MatchStatus status,
			int currentInnings,
			Integer targetScore,
			String result,
			String striker,
			String nonStriker,
			String bowler,
			String lastCompletedOverBowler,
			boolean resetTeamAOversAndWickets,
			boolean resetTeamBOversAndWickets) {
	}

	private static String resolveNonStriker(String requestNonStriker, String currentNonStriker) {
		if (requestNonStriker != null && !requestNonStriker.isBlank()) {
			return requestNonStriker.trim();
		}
		return currentNonStriker;
	}

	private static String resolveDismissedBatsman(
			String requestedDismissed,
			String striker,
			String nonStriker) {
		if (requestedDismissed == null || requestedDismissed.isBlank()) {
			return striker;
		}
		String trimmed = requestedDismissed.trim();
		if (trimmed.equalsIgnoreCase(striker)) {
			return striker;
		}
		if (nonStriker != null && trimmed.equalsIgnoreCase(nonStriker)) {
			return nonStriker;
		}
		throw new InvalidDeliveryException("Dismissed batsman must be either the striker or non-striker");
	}

	private static int computeRunsForStrikeRotation(RecordDeliveryRequest request) {
		return switch (request.extraType()) {
			case NONE, NO_BALL -> request.runsScored();
			case BYE, LEG_BYE -> request.extras();
			case WIDE -> Math.max(0, request.extras() - 1);
		};
	}

	private static void validateDeliveryRequest(RecordDeliveryRequest request) {
		if (request == null) {
			throw new InvalidDeliveryException("Delivery request is required");
		}
		if (request.extraType() == null) {
			throw new InvalidDeliveryException("Extra type is required");
		}

		switch (request.extraType()) {
			case NONE -> {
				if (request.extras() != 0) {
					throw new InvalidDeliveryException("Extras must be 0 when extraType is NONE");
				}
				if (!VALID_BAT_RUNS.contains(request.runsScored())) {
					throw new InvalidDeliveryException("Normal runs must be one of 0, 1, 2, 3, 4, or 6");
				}
			}
			case WIDE -> {
				if (request.extras() < 1) {
					throw new InvalidDeliveryException("WIDE delivery must include at least 1 extra run");
				}
				if (request.runsScored() != 0) {
					throw new InvalidDeliveryException("Bat runs must be 0 on a WIDE delivery");
				}
			}
			case NO_BALL -> {
				if (request.extras() < 1) {
					throw new InvalidDeliveryException("NO_BALL delivery must include at least 1 extra run");
				}
				if (!VALID_BAT_RUNS.contains(request.runsScored())) {
					throw new InvalidDeliveryException("Runs scored on NO_BALL must be 0, 1, 2, 3, 4, or 6");
				}
			}
			case BYE, LEG_BYE -> {
				if (request.extras() < 1) {
					throw new InvalidDeliveryException(
							request.extraType() + " delivery must include at least 1 extra run");
				}
				if (request.runsScored() != 0) {
					throw new InvalidDeliveryException("Bat runs must be 0 on a " + request.extraType() + " delivery");
				}
			}
		}

		if (request.isWicket() && (request.wicketType() == null || request.wicketType().isBlank())) {
			throw new InvalidDeliveryException("Wicket type is required when isWicket is true");
		}
	}

	private static boolean isLegalDelivery(ExtraType extraType) {
		return extraType == ExtraType.NONE
				|| extraType == ExtraType.BYE
				|| extraType == ExtraType.LEG_BYE;
	}

	static int toTotalLegalBalls(double overs) {
		int completedOvers = (int) Math.floor(overs);
		int ballsInCurrentOver = (int) Math.round((overs - completedOvers) * 10);
		return completedOvers * 6 + ballsInCurrentOver;
	}

	static double toOversNotation(int totalLegalBalls) {
		int completedOvers = totalLegalBalls / 6;
		int ballsInCurrentOver = totalLegalBalls % 6;
		return completedOvers + (ballsInCurrentOver / 10.0);
	}
}
