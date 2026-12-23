package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Integration tests for {@link MatchSimulatorService} against MongoDB.
 */
@SpringBootTest(properties = {
		"app.simulator.enabled=true",
		"app.simulator.initial-delay-ms=60000"
})
class MatchSimulatorServiceIntegrationTest {

	@Autowired
	private MatchSimulatorService simulatorService;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private BallRepository ballRepository;

	@BeforeEach
	@AfterEach
	void cleanUpDemoMatch() {
		List<Ball> balls = ballRepository.findByMatchIdOrderBySequenceNumberAsc(MatchSimulatorService.DEMO_MATCH_ID);
		if (!balls.isEmpty()) {
			ballRepository.deleteAll(balls);
		}
		matchRepository.deleteById(MatchSimulatorService.DEMO_MATCH_ID);
	}

	@Test
	void simulateTickCreatesDemoMatchPersistsMonotonicDeliveriesAndStopsWhenCompleted() {
		simulatorService.simulateTick();
		simulatorService.simulateTick();
		simulatorService.simulateTick();

		Match demo = matchRepository.findById(MatchSimulatorService.DEMO_MATCH_ID).orElseThrow();
		assertEquals("India", demo.getTeamA());
		assertEquals("Australia", demo.getTeamB());
		assertEquals(MatchStatus.LIVE, demo.getStatus());

		List<Ball> deliveries = ballRepository.findByMatchIdOrderBySequenceNumberAsc(MatchSimulatorService.DEMO_MATCH_ID);
		assertEquals(3, deliveries.size());
		assertEquals(1L, deliveries.get(0).getSequenceNumber());
		assertEquals(2L, deliveries.get(1).getSequenceNumber());
		assertEquals(3L, deliveries.get(2).getSequenceNumber());

		int expectedRuns = deliveries.stream().mapToInt(b -> b.getRunsScored() + b.getExtras()).sum();
		assertEquals(expectedRuns, demo.getTeamAScore());

		// Calling ensureDemoMatchExists again preserves existing score
		Match reloaded = simulatorService.ensureDemoMatchExists();
		assertEquals(expectedRuns, reloaded.getTeamAScore());

		// Mark completed and verify no further deliveries are generated
		demo.setStatus(MatchStatus.COMPLETED);
		matchRepository.save(demo);

		simulatorService.simulateTick();
		assertEquals(3, ballRepository.findByMatchIdOrderBySequenceNumberAsc(MatchSimulatorService.DEMO_MATCH_ID).size());
		assertTrue(matchRepository.findById(MatchSimulatorService.DEMO_MATCH_ID)
				.map(m -> m.getStatus() == MatchStatus.COMPLETED)
				.orElse(false));
	}
}
