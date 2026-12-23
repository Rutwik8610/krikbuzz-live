package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.exception.InvalidDeliveryException;
import com.krikbuzz.backend.exception.MatchCompletedException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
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
	private final ConcurrentHashMap<String, ReentrantLock> matchLocks = new ConcurrentHashMap<>();

	public ScoringService(
			MatchRepository matchRepository,
			BallRepository ballRepository,
			MongoOperations mongoOperations) {
		this.matchRepository = matchRepository;
		this.ballRepository = ballRepository;
		this.mongoOperations = mongoOperations;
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

			if (match.getStatus() == MatchStatus.COMPLETED) {
				throw new MatchCompletedException("Cannot record delivery for a completed match");
			}

			boolean battingTeamA = match.getCurrentInnings() % 2 == 1;
			int currentWickets = battingTeamA ? match.getTeamAWickets() : match.getTeamBWickets();
			double currentOvers = battingTeamA ? match.getTeamAOvers() : match.getTeamBOvers();

			if (request.isWicket() && currentWickets >= MAX_WICKETS) {
				throw new InvalidDeliveryException("All 10 wickets have already fallen in this innings");
			}

			boolean legalDelivery = isLegalDelivery(request.extraType());
			int totalLegalBalls = toTotalLegalBalls(currentOvers);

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

			long nextSequence = ballRepository.findTopByMatchIdOrderBySequenceNumberDesc(matchId)
					.map(last -> last.getSequenceNumber() + 1)
					.orElse(1L);

			Ball ball = new Ball(
					matchId,
					match.getCurrentInnings(),
					overNumber,
					ballNumber,
					nextSequence,
					request.batsman(),
					request.bowler());
			ball.setRunsScored(request.runsScored());
			ball.setExtras(request.extras());
			ball.setExtraType(request.extraType());
			ball.setWicket(request.isWicket());
			ball.setWicketType(request.isWicket() ? request.wicketType() : null);
			ball.setCommentary(request.commentary());

			Ball savedBall = ballRepository.save(ball);

			int totalRuns = request.runsScored() + request.extras();
			int wicketIncrement = request.isWicket() ? 1 : 0;

			try {
				Match updatedMatch = applyAtomicMatchUpdate(
						matchId, battingTeamA, totalRuns, wicketIncrement, updatedOvers);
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

			return BallResponse.from(savedBall);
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
			double updatedOvers) {
		String scoreField = battingTeamA ? "teamAScore" : "teamBScore";
		String wicketsField = battingTeamA ? "teamAWickets" : "teamBWickets";
		String oversField = battingTeamA ? "teamAOvers" : "teamBOvers";

		Query query = Query.query(
				Criteria.where("_id").is(matchId)
						.and("status").ne(MatchStatus.COMPLETED));

		Update update = new Update()
				.set("status", MatchStatus.LIVE)
				.inc(scoreField, totalRuns)
				.inc(wicketsField, wicketIncrement)
				.set(oversField, updatedOvers);

		return mongoOperations.findAndModify(
				query,
				update,
				FindAndModifyOptions.options().returnNew(true),
				Match.class);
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
