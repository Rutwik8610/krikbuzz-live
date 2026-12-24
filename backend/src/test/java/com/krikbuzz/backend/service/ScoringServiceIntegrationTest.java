package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.exception.InvalidDeliveryException;
import com.krikbuzz.backend.exception.MatchCompletedException;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Integration tests for {@link ScoringService} against MongoDB.
 */
@SpringBootTest
class ScoringServiceIntegrationTest {

	@Autowired
	private ScoringService scoringService;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private BallRepository ballRepository;

	private String createdMatchId;

	@AfterEach
	void cleanUp() {
		if (createdMatchId != null) {
			List<Ball> balls = ballRepository.findByMatchIdOrderBySequenceNumberAsc(createdMatchId);
			ballRepository.deleteAll(balls);
			matchRepository.deleteById(createdMatchId);
			createdMatchId = null;
		}
	}

	@Test
	void recordsDeliveriesUpdatesScoresOversWicketsAndPreventsCompletedUpdates() {
		Match match = matchRepository.save(new Match("India", "Australia", "Wankhede", MatchType.T20));
		createdMatchId = match.getId();

		// Innings 1: 6 legal deliveries + 1 wide + 1 no-ball (with 6 off bat)
		BallResponse b1 = scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rohit", "Starc", 4, 0, ExtraType.NONE, false, null, "Four"));
		BallResponse b2 = scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rohit", "Starc", 0, 1, ExtraType.WIDE, false, null, "Wide"));
		BallResponse b3 = scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rohit", "Starc", 6, 1, ExtraType.NO_BALL, false, null, "No ball six"));
		BallResponse b4 = scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rohit", "Starc", 0, 0, ExtraType.NONE, true, "BOWLED", "Clean bowled"));
		BallResponse b5 = scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Kohli", "Starc", 1, 0, ExtraType.NONE, false, null, "Single"));
		BallResponse b6 = scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Gill", "Starc", 0, 2, ExtraType.BYE, false, null, "Two byes"));
		BallResponse b7 = scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Gill", "Starc", 2, 0, ExtraType.NONE, false, null, "Two runs"));
		BallResponse b8 = scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Gill", "Starc", 3, 0, ExtraType.NONE, false, null, "Three runs"));

		assertEquals(1L, b1.sequenceNumber());
		assertEquals(2L, b2.sequenceNumber());
		assertEquals(8L, b8.sequenceNumber());

		Match afterInnings1 = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(MatchStatus.LIVE, afterInnings1.getStatus());
		assertEquals(20, afterInnings1.getTeamAScore());
		assertEquals(1, afterInnings1.getTeamAWickets());
		assertEquals(1.0, afterInnings1.getTeamAOvers());

		// Switch to innings 2 and record a leg bye
		afterInnings1.setCurrentInnings(2);
		matchRepository.save(afterInnings1);

		BallResponse b9 = scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Head", "Bumrah", 0, 1, ExtraType.LEG_BYE, false, null, "Leg bye"));
		assertEquals(9L, b9.sequenceNumber());
		assertEquals(2, b9.innings());

		Match afterInnings2 = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(1, afterInnings2.getTeamBScore());
		assertEquals(0, afterInnings2.getTeamBWickets());
		assertEquals(0.1, afterInnings2.getTeamBOvers());

		// Mark match completed and verify further scoring is rejected
		afterInnings2.setStatus(MatchStatus.COMPLETED);
		matchRepository.save(afterInnings2);

		assertThrows(MatchCompletedException.class, () -> scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Head", "Bumrah", 1, 0, ExtraType.NONE, false, null, null)));

		assertEquals(9, ballRepository.findByMatchIdOrderBySequenceNumberAsc(createdMatchId).size());
	}

	@Test
	void tracksTwoBatsmenAndRotatesStrikeAcrossSinglesBoundariesOverEndAndWicket() {
		Match match = matchRepository.save(new Match("India", "Australia", "MCG", MatchType.T20));
		createdMatchId = match.getId();

		// Ball 1: Rohit + Gill, 1 run -> swap (Gill on strike)
		scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rohit", "Gill", "Starc", 1, 0, ExtraType.NONE, false, null, null, "1"));
		Match after1 = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals("Gill", after1.getCurrentStriker());
		assertEquals("Rohit", after1.getCurrentNonStriker());

		// Ball 2: Gill hits 4 -> no swap (Gill stays on strike)
		scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Gill", null, "Starc", 4, 0, ExtraType.NONE, false, null, null, "4"));
		Match after2 = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals("Gill", after2.getCurrentStriker());
		assertEquals("Rohit", after2.getCurrentNonStriker());

		// Wide: no legal ball, no swap
		scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Gill", null, "Starc", 0, 1, ExtraType.WIDE, false, null, null, "WD"));
		Match afterWide = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(0.2, afterWide.getTeamAOvers());
		assertEquals("Gill", afterWide.getCurrentStriker());

		// Balls 3, 4, 5, 6 (all dots) -> end of over swaps ends (Rohit on strike)
		for (int i = 0; i < 4; i++) {
			scoringService.recordDelivery(createdMatchId,
					new RecordDeliveryRequest("Gill", null, "Starc", 0, 0, ExtraType.NONE, false, null, null, "Dot"));
		}
		Match afterOver = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(1.0, afterOver.getTeamAOvers());
		assertEquals("Rohit", afterOver.getCurrentStriker());
		assertEquals("Gill", afterOver.getCurrentNonStriker());

		// Wicket: Rohit bowled -> striker cleared, Gill remains at crease
		scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rohit", null, "Cummins", 0, 0, ExtraType.NONE, true, "BOWLED", "Rohit", "Out"));
		Match afterWicket = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(null, afterWicket.getCurrentStriker());
		assertEquals("Gill", afterWicket.getCurrentNonStriker());
	}

	@Test
	void enforcesBowlerChangeAfterCompletedOverAndRejectsConsecutiveOvers() {
		Match match = matchRepository.save(new Match("India", "Australia", "MCG", MatchType.T20));
		createdMatchId = match.getId();

		// Over 1 by Starc: 1 wide + 6 legal balls
		scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rohit", "Gill", "Starc", 0, 1, ExtraType.WIDE, false, null, null, "WD"));
		for (int i = 0; i < 6; i++) {
			scoringService.recordDelivery(createdMatchId,
					new RecordDeliveryRequest("Rohit", "Gill", "Starc", 1, 0, ExtraType.NONE, false, null, null, "1"));
		}

		Match afterOver1 = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(1.0, afterOver1.getTeamAOvers());
		assertEquals(null, afterOver1.getCurrentBowler());
		assertEquals("Starc", afterOver1.getLastCompletedOverBowler());

		// Same bowler cannot bowl consecutive over
		assertThrows(InvalidDeliveryException.class, () -> scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rohit", "Gill", "Starc", 0, 0, ExtraType.NONE, false, null, null, "Dot")));

		// New bowler Cummins can start over 2
		scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rohit", "Gill", "Cummins", 0, 0, ExtraType.NONE, false, null, null, "Dot"));
		Match afterOver2Ball1 = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(1.1, afterOver2Ball1.getTeamAOvers());
		assertEquals("Cummins", afterOver2Ball1.getCurrentBowler());
	}

	@Test
	void completesT20MatchWithWinByWicketsWinByRunsAndTieResults() {
		// 1) Win by wickets when chasing team reaches target
		Match chaseMatch = new Match("India", "Australia", "Wankhede", MatchType.T20);
		chaseMatch.setTeamAScore(120);
		chaseMatch.setTeamAWickets(10);
		chaseMatch.setTeamAOvers(19.4);
		chaseMatch.setCurrentInnings(2);
		chaseMatch.setTargetScore(121);
		chaseMatch.setTeamBScore(118);
		chaseMatch.setTeamBWickets(3);
		chaseMatch.setTeamBOvers(18.2);
		chaseMatch.setStatus(MatchStatus.LIVE);
		createdMatchId = matchRepository.save(chaseMatch).getId();

		scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Maxwell", "Cummins", "Bumrah", 4, 0, ExtraType.NONE, false, null, null, "4"));
		Match wonByWickets = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(MatchStatus.COMPLETED, wonByWickets.getStatus());
		assertEquals("Australia won by 7 wickets", wonByWickets.getResult());
		assertThrows(MatchCompletedException.class, () -> scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Maxwell", "Cummins", "Bumrah", 1, 0, ExtraType.NONE, false, null, null, "1")));

		// Clean up first match before testing win by runs & tie
		ballRepository.deleteAll(ballRepository.findByMatchIdOrderBySequenceNumberAsc(createdMatchId));
		matchRepository.deleteById(createdMatchId);

		// 2) Win by runs when 20 overs completed below target
		Match defendMatch = new Match("India", "England", "Eden Gardens", MatchType.T20);
		defendMatch.setTeamAScore(160);
		defendMatch.setTeamAWickets(6);
		defendMatch.setTeamAOvers(20.0);
		defendMatch.setCurrentInnings(2);
		defendMatch.setTargetScore(161);
		defendMatch.setTeamBScore(145);
		defendMatch.setTeamBWickets(7);
		defendMatch.setTeamBOvers(19.5);
		defendMatch.setStatus(MatchStatus.LIVE);
		createdMatchId = matchRepository.save(defendMatch).getId();

		scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Buttler", "Root", "Arshdeep", 1, 0, ExtraType.NONE, false, null, null, "1"));
		Match wonByRuns = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(MatchStatus.COMPLETED, wonByRuns.getStatus());
		assertEquals("India won by 14 runs", wonByRuns.getResult());

		ballRepository.deleteAll(ballRepository.findByMatchIdOrderBySequenceNumberAsc(createdMatchId));
		matchRepository.deleteById(createdMatchId);

		// 3) Tie when chasing team finishes all out equal to first innings score
		Match tiedMatch = new Match("India", "Pakistan", "MCG", MatchType.T20);
		tiedMatch.setTeamAScore(150);
		tiedMatch.setTeamAWickets(8);
		tiedMatch.setTeamAOvers(20.0);
		tiedMatch.setCurrentInnings(2);
		tiedMatch.setTargetScore(151);
		tiedMatch.setTeamBScore(150);
		tiedMatch.setTeamBWickets(9);
		tiedMatch.setTeamBOvers(19.4);
		tiedMatch.setStatus(MatchStatus.LIVE);
		createdMatchId = matchRepository.save(tiedMatch).getId();

		scoringService.recordDelivery(createdMatchId,
				new RecordDeliveryRequest("Rauf", "Shaheen", "Bumrah", 0, 0, ExtraType.NONE, true, "BOWLED", "Rauf", "Out"));
		Match tiedResult = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(MatchStatus.COMPLETED, tiedResult.getStatus());
		assertEquals("Match tied", tiedResult.getResult());
	}
}
