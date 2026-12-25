package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.MatchRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.Random;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link MatchSimulatorService}.
 */
@ExtendWith(MockitoExtension.class)
class MatchSimulatorServiceTest {

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private ScoringService scoringService;

	private MatchSimulatorService simulatorService;

	@BeforeEach
	void setUp() {
		simulatorService = new MatchSimulatorService(matchRepository, scoringService);
	}

	@Test
	void ensureDemoMatchExistsCreatesIndiaVsAustraliaWhenAbsent() {
		when(matchRepository.findById(MatchSimulatorService.DEMO_MATCH_ID)).thenReturn(Optional.empty());
		when(matchRepository.save(any(Match.class))).thenAnswer(inv -> inv.getArgument(0));

		Match demo = simulatorService.ensureDemoMatchExists();

		assertEquals(MatchSimulatorService.DEMO_MATCH_ID, demo.getId());
		assertEquals("India", demo.getTeamA());
		assertEquals("Australia", demo.getTeamB());
		assertEquals(MatchType.T20, demo.getMatchType());
		assertEquals(MatchStatus.UPCOMING, demo.getStatus());
	}

	@Test
	void ensureDemoMatchExistsPreservesExistingScoreOnRestart() {
		Match existing = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		existing.setId(MatchSimulatorService.DEMO_MATCH_ID);
		existing.setStatus(MatchStatus.LIVE);
		existing.setTeamAScore(84);
		existing.setTeamAWickets(2);
		existing.setTeamAOvers(9.3);

		when(matchRepository.findById(MatchSimulatorService.DEMO_MATCH_ID)).thenReturn(Optional.of(existing));

		Match result = simulatorService.ensureDemoMatchExists();

		assertEquals(84, result.getTeamAScore());
		assertEquals(2, result.getTeamAWickets());
		assertEquals(9.3, result.getTeamAOvers());
		verify(matchRepository, never()).save(any());
	}

	@Test
	void simulateTickDoesNothingWhenMatchIsCompleted() {
		Match completed = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		completed.setId(MatchSimulatorService.DEMO_MATCH_ID);
		completed.setStatus(MatchStatus.COMPLETED);

		when(matchRepository.findById(MatchSimulatorService.DEMO_MATCH_ID)).thenReturn(Optional.of(completed));

		simulatorService.simulateTick();

		verify(scoringService, never()).recordDelivery(any(), any());
	}

	@Test
	void simulateTickResetsAndRestartsDemoMatchAfterPauseTicks() {
		Match completed = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		completed.setId(MatchSimulatorService.DEMO_MATCH_ID);
		completed.setStatus(MatchStatus.COMPLETED);

		Match fresh = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		fresh.setId(MatchSimulatorService.DEMO_MATCH_ID);
		fresh.setStatus(MatchStatus.UPCOMING);

		when(matchRepository.findById(MatchSimulatorService.DEMO_MATCH_ID)).thenReturn(Optional.of(completed));
		when(matchRepository.save(any(Match.class))).thenReturn(fresh);
		when(scoringService.recordDelivery(eq(MatchSimulatorService.DEMO_MATCH_ID), any(RecordDeliveryRequest.class)))
				.thenReturn(new BallResponse(
						"b-1", MatchSimulatorService.DEMO_MATCH_ID, 1, 0, 1, 1L,
						"Rohit Sharma", "Mitchell Starc", 1, 0, ExtraType.NONE, false, null, "Single", Instant.now()));

		// 20 pause ticks do not record a delivery
		for (int i = 0; i < 20; i++) {
			simulatorService.simulateTick();
		}
		verify(scoringService, never()).recordDelivery(any(), any());

		// 21st tick resets demo match and records the first delivery of the new match
		simulatorService.simulateTick();
		verify(matchRepository).save(any(Match.class));
		verify(scoringService).recordDelivery(eq(MatchSimulatorService.DEMO_MATCH_ID), any(RecordDeliveryRequest.class));
	}

	@Test
	void simulateTickDelegatesDeliveryToScoringService() {
		Match live = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		live.setId(MatchSimulatorService.DEMO_MATCH_ID);
		live.setStatus(MatchStatus.LIVE);

		when(matchRepository.findById(MatchSimulatorService.DEMO_MATCH_ID)).thenReturn(Optional.of(live));
		when(scoringService.recordDelivery(eq(MatchSimulatorService.DEMO_MATCH_ID), any(RecordDeliveryRequest.class)))
				.thenReturn(new BallResponse(
						"b-1", MatchSimulatorService.DEMO_MATCH_ID, 1, 0, 1, 1L,
						"Rohit Sharma", "Mitchell Starc", 1, 0, ExtraType.NONE, false, null, "Single", Instant.now()));

		simulatorService.simulateTick();

		ArgumentCaptor<RecordDeliveryRequest> captor = ArgumentCaptor.forClass(RecordDeliveryRequest.class);
		verify(scoringService).recordDelivery(eq(MatchSimulatorService.DEMO_MATCH_ID), captor.capture());
		assertNotNull(captor.getValue().batsman());
		assertNotNull(captor.getValue().bowler());
		assertNotNull(captor.getValue().extraType());
	}

	@Test
	void generateRealisticDeliveryProducesValidOutcomesAcrossSeededRuns() {
		Match match = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		match.setId(MatchSimulatorService.DEMO_MATCH_ID);
		Random seeded = new Random(42L);

		boolean sawWicket = false;
		boolean sawExtra = false;
		boolean sawBoundary = false;

		for (int i = 0; i < 200; i++) {
			RecordDeliveryRequest delivery = simulatorService.generateRealisticDelivery(match, seeded);
			assertNotNull(delivery.nonStriker());
			assertEquals(false, delivery.batsman().equalsIgnoreCase(delivery.nonStriker()));
			if (delivery.isWicket()) {
				sawWicket = true;
				assertNotNull(delivery.wicketType());
				assertNotNull(delivery.dismissedBatsman());
			}
			if (delivery.extraType() != ExtraType.NONE) {
				sawExtra = true;
				assertTrue(delivery.extras() >= 1);
			}
			if (delivery.runsScored() == 4 || delivery.runsScored() == 6) {
				sawBoundary = true;
			}
		}

		assertTrue(sawWicket);
		assertTrue(sawExtra);
		assertTrue(sawBoundary);
	}

	@Test
	void simulatorPreservesMidOverBowlerAndAvoidsConsecutiveOversBySameBowler() {
		Match midOver = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		midOver.setId(MatchSimulatorService.DEMO_MATCH_ID);
		midOver.setTeamAOvers(0.3);
		midOver.setCurrentBowler("Pat Cummins");

		RecordDeliveryRequest midOverDelivery =
				simulatorService.generateRealisticDelivery(midOver, new Random(1L));
		assertEquals("Pat Cummins", midOverDelivery.bowler());

		Match newOver = new Match("India", "Australia", "Wankhede Stadium", MatchType.T20);
		newOver.setId(MatchSimulatorService.DEMO_MATCH_ID);
		newOver.setTeamAOvers(1.0);
		newOver.setCurrentBowler(null);
		newOver.setLastCompletedOverBowler("Pat Cummins");

		RecordDeliveryRequest newOverDelivery =
				simulatorService.generateRealisticDelivery(newOver, new Random(1L));
		assertEquals(false, "Pat Cummins".equalsIgnoreCase(newOverDelivery.bowler()));
	}
}
