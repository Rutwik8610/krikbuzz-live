package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.exception.MatchCompletedException;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.TossDecision;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.CommentaryRepository;
import com.krikbuzz.backend.repository.InningsSummaryRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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
	private final BallRepository ballRepository;
	private final CommentaryRepository commentaryRepository;
	private final InningsSummaryRepository inningsSummaryRepository;
	private final boolean loopEnabled;
	private final int resetDelayTicks;
	private int completedPauseTicks = 0;

	public MatchSimulatorService(MatchRepository matchRepository, ScoringService scoringService) {
		this(matchRepository, scoringService, null, null, null, true, 20);
	}

	@Autowired
	public MatchSimulatorService(
			MatchRepository matchRepository,
			ScoringService scoringService,
			BallRepository ballRepository,
			CommentaryRepository commentaryRepository,
			InningsSummaryRepository inningsSummaryRepository,
			@Value("${app.simulator.loop-enabled:true}") boolean loopEnabled,
			@Value("${app.simulator.reset-delay-ticks:20}") int resetDelayTicks) {
		this.matchRepository = matchRepository;
		this.scoringService = scoringService;
		this.ballRepository = ballRepository;
		this.commentaryRepository = commentaryRepository;
		this.inningsSummaryRepository = inningsSummaryRepository;
		this.loopEnabled = loopEnabled;
		this.resetDelayTicks = Math.max(0, resetDelayTicks);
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
			if (!loopEnabled) {
				log.debug("Demo match {} already completed; simulator idle.", DEMO_MATCH_ID);
				return;
			}
			completedPauseTicks++;
			if (completedPauseTicks <= resetDelayTicks) {
				log.debug("Demo match {} completed; pausing before restart ({}/{})",
						DEMO_MATCH_ID, completedPauseTicks, resetDelayTicks);
				return;
			}
			demoMatch = resetDemoMatch();
		} else {
			completedPauseTicks = 0;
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
	}

	/**
	 * Returns the existing {@code demo} match without resetting its state, or creates it if missing.
	 */
	public Match ensureDemoMatchExists() {
		return matchRepository.findById(DEMO_MATCH_ID).orElseGet(this::createDemoMatchSafely);
	}

	private Match resetDemoMatch() {
		completedPauseTicks = 0;
		if (ballRepository != null) {
			ballRepository.deleteAll(
					ballRepository.findByMatchIdOrderBySequenceNumberAsc(DEMO_MATCH_ID));
		}
		if (commentaryRepository != null) {
			commentaryRepository.deleteAll(
					commentaryRepository.findByMatchIdOrderBySequenceNumberAsc(DEMO_MATCH_ID));
		}
		if (inningsSummaryRepository != null) {
			inningsSummaryRepository.deleteAll(
					inningsSummaryRepository.findByMatchIdOrderByInningsAsc(DEMO_MATCH_ID));
		}
		Match fresh = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		fresh.setId(DEMO_MATCH_ID);
		fresh.setTossWinner("India");
		fresh.setTossDecision(TossDecision.BAT);
		Match saved = matchRepository.save(fresh);
		log.info("Restarted demo match '{}' after completion pause.", DEMO_MATCH_ID);
		return saved;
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

	RecordDeliveryRequest generateRealisticDelivery(Match match, RandomGenerator random) {
		boolean battingTeamA = match.getCurrentInnings() % 2 == 1;
		int wicketsFallen = battingTeamA ? match.getTeamAWickets() : match.getTeamBWickets();

		List<String> batters = battingTeamA ? INDIA_BATTERS : AUSTRALIA_BATTERS;
		List<String> bowlers = battingTeamA ? AUSTRALIA_BOWLERS : INDIA_BOWLERS;

		String striker = match.getCurrentStriker();
		String nonStriker = match.getCurrentNonStriker();

		if (striker == null && nonStriker == null) {
			striker = batters.get(0);
			nonStriker = batters.get(1);
		} else if (striker == null) {
			striker = selectNextBatter(batters, wicketsFallen + 1, nonStriker);
		} else if (nonStriker == null) {
			nonStriker = selectNextBatter(batters, wicketsFallen + 1, striker);
		}

		String batsman = striker;
		int currentOver = (int) Math.floor(battingTeamA ? match.getTeamAOvers() : match.getTeamBOvers());
		String bowler = selectBowler(bowlers, currentOver, match.getCurrentBowler(), match.getLastCompletedOverBowler());

		// Weighted realistic cricket outcome (0-99)
		int roll = random.nextInt(100);
		if (roll < 30) {
			return new RecordDeliveryRequest(batsman, nonStriker, bowler, 0, 0, ExtraType.NONE, false, null, null,
					"Good length delivery, defended solidly.");
		}
		if (roll < 60) {
			return new RecordDeliveryRequest(batsman, nonStriker, bowler, 1, 0, ExtraType.NONE, false, null, null,
					"Worked into the gap for a single.");
		}
		if (roll < 72) {
			return new RecordDeliveryRequest(batsman, nonStriker, bowler, 2, 0, ExtraType.NONE, false, null, null,
					"Driven through the covers for a couple.");
		}
		if (roll < 75) {
			return new RecordDeliveryRequest(batsman, nonStriker, bowler, 3, 0, ExtraType.NONE, false, null, null,
					"Timed well into the deep, three runs taken.");
		}
		if (roll < 86) {
			return new RecordDeliveryRequest(batsman, nonStriker, bowler, 4, 0, ExtraType.NONE, false, null, null,
					"Cracking shot! Races away to the boundary for four.");
		}
		if (roll < 92) {
			return new RecordDeliveryRequest(batsman, nonStriker, bowler, 6, 0, ExtraType.NONE, false, null, null,
					"Launched over the ropes for a massive six!");
		}
		if (roll < 95) {
			return new RecordDeliveryRequest(batsman, nonStriker, bowler, 0, 1, ExtraType.WIDE, false, null, null,
					"Wayward down the leg side, called wide.");
		}
		if (roll < 97) {
			return new RecordDeliveryRequest(batsman, nonStriker, bowler, 1, 1, ExtraType.NO_BALL, false, null, null,
					"Overstepped! No-ball and a single taken.");
		}

		String wicketType = WICKET_TYPES.get(random.nextInt(WICKET_TYPES.size()));
		String dismissed = "RUN_OUT".equals(wicketType) && random.nextBoolean() ? nonStriker : batsman;
		return new RecordDeliveryRequest(batsman, nonStriker, bowler, 0, 0, ExtraType.NONE, true, wicketType,
				dismissed, "OUT! " + dismissed + " departs (" + wicketType + ").");
	}

	private static String selectNextBatter(List<String> batters, int preferredIndex, String partner) {
		int startIdx = Math.min(Math.max(preferredIndex, 0), batters.size() - 1);
		for (int i = startIdx; i < batters.size(); i++) {
			if (!batters.get(i).equalsIgnoreCase(partner)) {
				return batters.get(i);
			}
		}
		for (String candidate : batters) {
			if (!candidate.equalsIgnoreCase(partner)) {
				return candidate;
			}
		}
		return batters.get(0);
	}

	private static String selectBowler(
			List<String> bowlers,
			int currentOver,
			String currentBowler,
			String lastCompletedOverBowler) {
		if (currentBowler != null && !currentBowler.isBlank()) {
			return currentBowler;
		}
		int index = Math.floorMod(currentOver, bowlers.size());
		String candidate = bowlers.get(index);
		if (lastCompletedOverBowler != null && candidate.equalsIgnoreCase(lastCompletedOverBowler)) {
			candidate = bowlers.get((index + 1) % bowlers.size());
		}
		return candidate;
	}
}
