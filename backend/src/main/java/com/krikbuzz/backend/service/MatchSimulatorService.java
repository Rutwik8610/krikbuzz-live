package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.exception.MatchCompletedException;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.TossDecision;
import com.krikbuzz.backend.repository.MatchRepository;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Scheduled simulator that maintains an automatic India vs Australia T20 demo match
 * and records realistic ball-by-ball deliveries via {@link ScoringService}.
 */
@Service
@EnableScheduling
@ConditionalOnProperty(name = "app.simulator.enabled", havingValue = "true", matchIfMissing = true)
public class MatchSimulatorService {

	public static final String DEMO_MATCH_ID = "demo";
	private static final int T20_MAX_OVERS = 20;
	private static final int MAX_WICKETS = 10;

	private static final Logger log = LoggerFactory.getLogger(MatchSimulatorService.class);

	private static final List<String> INDIA_BATTERS = List.of(
			"Rohit Sharma", "Shubman Gill", "Virat Kohli", "Suryakumar Yadav",
			"Rishabh Pant", "Hardik Pandya", "Ravindra Jadeja", "Axar Patel",
			"Kuldeep Yadav", "Jasprit Bumrah", "Mohammed Siraj");

	private static final List<String> AUSTRALIA_BATTERS = List.of(
			"Travis Head", "Mitchell Marsh", "Steve Smith", "Glenn Maxwell",
			"Marcus Stoinis", "Josh Inglis", "Tim David", "Pat Cummins",
			"Mitchell Starc", "Adam Zampa", "Josh Hazlewood");

	private static final List<String> INDIA_BOWLERS = List.of(
			"Jasprit Bumrah", "Mohammed Siraj", "Hardik Pandya", "Kuldeep Yadav", "Ravindra Jadeja");

	private static final List<String> AUSTRALIA_BOWLERS = List.of(
			"Mitchell Starc", "Pat Cummins", "Josh Hazlewood", "Adam Zampa", "Glenn Maxwell");

	private static final List<String> WICKET_TYPES = List.of(
			"BOWLED", "CAUGHT", "LBW", "RUN_OUT", "STUMPED");

	private final MatchRepository matchRepository;
	private final ScoringService scoringService;

	public MatchSimulatorService(MatchRepository matchRepository, ScoringService scoringService) {
		this.matchRepository = matchRepository;
		this.scoringService = scoringService;
	}

	/**
	 * Periodically generates and records one delivery for the demo match while it is active.
	 */
	@Scheduled(
			initialDelayString = "${app.simulator.initial-delay-ms:3000}",
			fixedDelayString = "${app.simulator.interval-ms:3000}")
	public void simulateScheduledDelivery() {
		try {
			simulateTick();
		} catch (MatchCompletedException ex) {
			log.debug("Demo match {} is completed; skipping delivery generation.", DEMO_MATCH_ID);
		} catch (Exception ex) {
			log.error("Unexpected error while simulating delivery for match {}", DEMO_MATCH_ID, ex);
		}
	}

	/**
	 * Ensures the demo match exists and records a single simulated delivery if the match is active.
	 */
	public void simulateTick() {
		Match demoMatch = ensureDemoMatchExists();

		if (demoMatch.getStatus() == MatchStatus.COMPLETED) {
			log.debug("Demo match {} already completed; simulator idle.", DEMO_MATCH_ID);
			return;
		}

		if (advanceInningsOrCompleteIfNeeded(demoMatch)) {
			return;
		}

		RecordDeliveryRequest delivery = generateRealisticDelivery(demoMatch, ThreadLocalRandom.current());
		BallResponse recorded = scoringService.recordDelivery(DEMO_MATCH_ID, delivery);
		log.info("Simulated delivery for match {}: seq={}, innings={}, {}.{}: {} ({}, extras={}, wicket={})",
				DEMO_MATCH_ID,
				recorded.sequenceNumber(),
				recorded.innings(),
				recorded.overNumber(),
				recorded.ballNumber(),
				recorded.runsScored(),
				recorded.extraType(),
				recorded.extras(),
				recorded.isWicket());

		matchRepository.findById(DEMO_MATCH_ID).ifPresent(this::advanceInningsOrCompleteIfNeeded);
	}

	/**
	 * Returns the existing {@code demo} match without resetting its state, or creates it if missing.
	 */
	public Match ensureDemoMatchExists() {
		return matchRepository.findById(DEMO_MATCH_ID).orElseGet(this::createDemoMatchSafely);
	}

	private Match createDemoMatchSafely() {
		Match demo = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		demo.setId(DEMO_MATCH_ID);
		demo.setTossWinner("India");
		demo.setTossDecision(TossDecision.BAT);

		try {
			Match saved = matchRepository.save(demo);
			log.info("Created demo match '{}' (India vs Australia, T20 at Wankhede Stadium)", DEMO_MATCH_ID);
			return saved;
		} catch (DuplicateKeyException ex) {
			return matchRepository.findById(DEMO_MATCH_ID)
					.orElseThrow(() -> ex);
		}
	}

	private boolean advanceInningsOrCompleteIfNeeded(Match match) {
		if (match.getStatus() == MatchStatus.COMPLETED) {
			return true;
		}

		if (match.getCurrentInnings() == 1) {
			if (match.getTeamAWickets() >= MAX_WICKETS || match.getTeamAOvers() >= T20_MAX_OVERS) {
				match.setCurrentInnings(2);
				matchRepository.save(match);
				log.info("Demo match {} transitioning from 1st innings to 2nd innings.", DEMO_MATCH_ID);
			}
			return false;
		}

		if (match.getCurrentInnings() >= 2) {
			boolean inningsOver = match.getTeamBWickets() >= MAX_WICKETS || match.getTeamBOvers() >= T20_MAX_OVERS;
			boolean targetChased = match.getStatus() == MatchStatus.LIVE && match.getTeamBScore() > match.getTeamAScore();
			if (inningsOver || targetChased) {
				match.setStatus(MatchStatus.COMPLETED);
				matchRepository.save(match);
				log.info("Demo match {} completed. Final score: {} {}/{} vs {} {}/{}",
						DEMO_MATCH_ID,
						match.getTeamA(), match.getTeamAScore(), match.getTeamAWickets(),
						match.getTeamB(), match.getTeamBScore(), match.getTeamBWickets());
				return true;
			}
		}

		return false;
	}

	RecordDeliveryRequest generateRealisticDelivery(Match match, RandomGenerator random) {
		boolean battingTeamA = match.getCurrentInnings() % 2 == 1;
		int wicketsFallen = battingTeamA ? match.getTeamAWickets() : match.getTeamBWickets();

		List<String> batters = battingTeamA ? INDIA_BATTERS : AUSTRALIA_BATTERS;
		List<String> bowlers = battingTeamA ? AUSTRALIA_BOWLERS : INDIA_BOWLERS;

		String batsman = batters.get(Math.min(wicketsFallen, batters.size() - 1));
		int currentOver = (int) Math.floor(battingTeamA ? match.getTeamAOvers() : match.getTeamBOvers());
		String bowler = bowlers.get(currentOver % bowlers.size());

		// Weighted realistic cricket outcome (0-99)
		int roll = random.nextInt(100);
		if (roll < 30) {
			return new RecordDeliveryRequest(batsman, bowler, 0, 0, ExtraType.NONE, false, null,
					"Good length delivery, defended solidly.");
		}
		if (roll < 60) {
			return new RecordDeliveryRequest(batsman, bowler, 1, 0, ExtraType.NONE, false, null,
					"Worked into the gap for a single.");
		}
		if (roll < 72) {
			return new RecordDeliveryRequest(batsman, bowler, 2, 0, ExtraType.NONE, false, null,
					"Driven through the covers for a couple.");
		}
		if (roll < 75) {
			return new RecordDeliveryRequest(batsman, bowler, 3, 0, ExtraType.NONE, false, null,
					"Timed well into the deep, three runs taken.");
		}
		if (roll < 86) {
			return new RecordDeliveryRequest(batsman, bowler, 4, 0, ExtraType.NONE, false, null,
					"Cracking shot! Races away to the boundary for four.");
		}
		if (roll < 92) {
			return new RecordDeliveryRequest(batsman, bowler, 6, 0, ExtraType.NONE, false, null,
					"Launched over the ropes for a massive six!");
		}
		if (roll < 95) {
			return new RecordDeliveryRequest(batsman, bowler, 0, 1, ExtraType.WIDE, false, null,
					"Wayward down the leg side, called wide.");
		}
		if (roll < 97) {
			return new RecordDeliveryRequest(batsman, bowler, 1, 1, ExtraType.NO_BALL, false, null,
					"Overstepped! No-ball and a single taken.");
		}

		String wicketType = WICKET_TYPES.get(random.nextInt(WICKET_TYPES.size()));
		return new RecordDeliveryRequest(batsman, bowler, 0, 0, ExtraType.NONE, true, wicketType,
				"OUT! " + batsman + " departs (" + wicketType + ").");
	}
}
