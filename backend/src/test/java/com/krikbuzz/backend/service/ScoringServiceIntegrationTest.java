package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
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
}
