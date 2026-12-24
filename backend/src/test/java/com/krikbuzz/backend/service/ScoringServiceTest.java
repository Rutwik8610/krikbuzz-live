package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.MatchUpdateEvent;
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
import com.krikbuzz.backend.websocket.MatchUpdatePublisher;
import java.util.Optional;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/**
 * Unit tests for {@link ScoringService} cricket scoring rules and atomicity guards.
 */
@ExtendWith(MockitoExtension.class)
class ScoringServiceTest {

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private BallRepository ballRepository;

	@Mock
	private MongoOperations mongoOperations;

	@Mock
	private MatchUpdatePublisher matchUpdatePublisher;

	@Mock
	private LiveCommentaryService liveCommentaryService;

	@Mock
	private PredictionService predictionService;

	@Mock
	private InningsSummaryService inningsSummaryService;

	@InjectMocks
	private ScoringService scoringService;

	@Test
	void legalDeliveryAtEndOfOverRollsOverFromPointFiveToOnePointZero() {
		Match match = new Match("India", "Australia", "MCG", MatchType.T20);
		match.setId("m-1");
		match.setStatus(MatchStatus.LIVE);
		match.setTeamAOvers(0.5);

		when(matchRepository.findById("m-1")).thenReturn(Optional.of(match));
		when(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("m-1"))
				.thenReturn(Optional.of(ballWithSequence(5L)));
		when(ballRepository.save(any(Ball.class))).thenAnswer(inv -> {
			Ball b = inv.getArgument(0);
			b.setId("b-6");
			return b;
		});
		when(mongoOperations.findAndModify(
				any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Match.class)))
				.thenReturn(match);

		BallResponse response = scoringService.recordDelivery(
				"m-1",
				new RecordDeliveryRequest("Rohit", "Starc", 4, 0, ExtraType.NONE, false, null, "Four!"));

		assertEquals(6L, response.sequenceNumber());
		assertEquals(0, response.overNumber());
		assertEquals(6, response.ballNumber());
		verify(matchUpdatePublisher).publishMatchUpdate(any(MatchUpdateEvent.class));

		ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations).findAndModify(
				any(Query.class), updateCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document setDoc = updateCaptor.getValue().getUpdateObject().get("$set", Document.class);
		Document incDoc = updateCaptor.getValue().getUpdateObject().get("$inc", Document.class);
		assertEquals(1.0, setDoc.getDouble("teamAOvers"));
		assertEquals(4, incDoc.getInteger("teamAScore"));
	}

	@Test
	void wideAndNoBallDoNotIncrementLegalOverCount() {
		Match match = new Match("India", "England", "Lord's", MatchType.ODI);
		match.setId("m-2");
		match.setStatus(MatchStatus.LIVE);
		match.setTeamAOvers(1.2);

		when(matchRepository.findById("m-2")).thenReturn(Optional.of(match));
		when(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("m-2"))
				.thenReturn(Optional.of(ballWithSequence(8L)));
		when(ballRepository.save(any(Ball.class))).thenAnswer(inv -> {
			Ball b = inv.getArgument(0);
			b.setId("b-9");
			return b;
		});
		when(mongoOperations.findAndModify(
				any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Match.class)))
				.thenReturn(match);

		BallResponse wideResponse = scoringService.recordDelivery(
				"m-2",
				new RecordDeliveryRequest("Gill", "Archer", 0, 1, ExtraType.WIDE, false, null, "Wide"));

		assertEquals(1, wideResponse.overNumber());
		assertEquals(3, wideResponse.ballNumber());
		assertEquals(9L, wideResponse.sequenceNumber());

		ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations).findAndModify(
				any(Query.class), updateCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document setDoc = updateCaptor.getValue().getUpdateObject().get("$set", Document.class);
		Document incDoc = updateCaptor.getValue().getUpdateObject().get("$inc", Document.class);
		assertEquals(1.2, setDoc.getDouble("teamAOvers"));
		assertEquals(1, incDoc.getInteger("teamAScore"));
	}

	@Test
	void secondInningsUpdatesTeamBFields() {
		Match match = new Match("India", "Australia", "SCG", MatchType.T20);
		match.setId("m-3");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(2);
		match.setTeamBOvers(0.0);

		when(matchRepository.findById("m-3")).thenReturn(Optional.of(match));
		when(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("m-3")).thenReturn(Optional.empty());
		when(ballRepository.save(any(Ball.class))).thenAnswer(inv -> {
			Ball b = inv.getArgument(0);
			b.setId("b-1");
			return b;
		});
		when(mongoOperations.findAndModify(
				any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Match.class)))
				.thenReturn(match);

		scoringService.recordDelivery(
				"m-3",
				new RecordDeliveryRequest("Head", "Bumrah", 0, 1, ExtraType.LEG_BYE, true, "RUN_OUT", "Out!"));

		ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations).findAndModify(
				any(Query.class), updateCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document setDoc = updateCaptor.getValue().getUpdateObject().get("$set", Document.class);
		Document incDoc = updateCaptor.getValue().getUpdateObject().get("$inc", Document.class);
		assertEquals(1, incDoc.getInteger("teamBScore"));
		assertEquals(1, incDoc.getInteger("teamBWickets"));
		assertEquals(0.1, setDoc.getDouble("teamBOvers"));
	}

	@Test
	void rejectsCompletedMatchInvalidRunsAndMissingWicketType() {
		Match completed = new Match("India", "Pakistan", "MCG", MatchType.T20);
		completed.setId("m-done");
		completed.setStatus(MatchStatus.COMPLETED);
		when(matchRepository.findById("m-done")).thenReturn(Optional.of(completed));

		assertThrows(MatchCompletedException.class, () -> scoringService.recordDelivery(
				"m-done",
				new RecordDeliveryRequest("Kohli", "Afridi", 1, 0, ExtraType.NONE, false, null, null)));

		assertThrows(InvalidDeliveryException.class, () -> scoringService.recordDelivery(
				"m-done",
				new RecordDeliveryRequest("Kohli", "Afridi", 5, 0, ExtraType.NONE, false, null, null)));

		assertThrows(InvalidDeliveryException.class, () -> scoringService.recordDelivery(
				"m-done",
				new RecordDeliveryRequest("Kohli", "Afridi", 0, 0, ExtraType.NONE, true, " ", null)));

		verify(ballRepository, never()).save(any());
	}

	@Test
	void rollsBackSavedBallWhenAtomicMatchUpdateReturnsNull() {
		Match match = new Match("India", "New Zealand", "Eden Gardens", MatchType.ODI);
		match.setId("m-race");
		match.setStatus(MatchStatus.LIVE);

		when(matchRepository.findById("m-race")).thenReturn(Optional.of(match));
		when(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("m-race")).thenReturn(Optional.empty());
		when(ballRepository.save(any(Ball.class))).thenAnswer(inv -> {
			Ball b = inv.getArgument(0);
			b.setId("b-rollback");
			return b;
		});
		when(mongoOperations.findAndModify(
				any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Match.class)))
				.thenReturn(null);

		assertThrows(MatchCompletedException.class, () -> scoringService.recordDelivery(
				"m-race",
				new RecordDeliveryRequest("Gill", "Boult", 2, 0, ExtraType.NONE, false, null, null)));

		verify(ballRepository).deleteById("b-rollback");
		verify(matchUpdatePublisher, never()).publishMatchUpdate(any());
		verify(liveCommentaryService, never()).generateCommentaryAsync(any(), any());
	}

	@Test
	void strikeRotatesOnSingleAndDoesNotRotateOnFourOrDouble() {
		Match match = new Match("India", "Australia", "MCG", MatchType.T20);
		match.setId("m-rot");
		match.setStatus(MatchStatus.LIVE);
		match.setTeamAOvers(0.1);
		match.setCurrentStriker("Rohit");
		match.setCurrentNonStriker("Gill");

		when(matchRepository.findById("m-rot")).thenReturn(Optional.of(match));
		when(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("m-rot"))
				.thenReturn(Optional.of(ballWithSequence(1L)));
		when(ballRepository.save(any(Ball.class))).thenAnswer(inv -> {
			Ball b = inv.getArgument(0);
			b.setId("b-rot");
			return b;
		});
		when(mongoOperations.findAndModify(
				any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Match.class)))
				.thenReturn(match);

		// 1 run swaps striker and non-striker
		scoringService.recordDelivery("m-rot",
				new RecordDeliveryRequest("Rohit", "Gill", "Starc", 1, 0, ExtraType.NONE, false, null, null, "1"));

		ArgumentCaptor<Update> singleCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations).findAndModify(
				any(Query.class), singleCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document singleSet = singleCaptor.getValue().getUpdateObject().get("$set", Document.class);
		assertEquals("Gill", singleSet.getString("currentStriker"));
		assertEquals("Rohit", singleSet.getString("currentNonStriker"));

		// 4 runs keeps striker and non-striker unchanged
		match.setTeamAOvers(0.2);
		scoringService.recordDelivery("m-rot",
				new RecordDeliveryRequest("Gill", "Rohit", "Starc", 4, 0, ExtraType.NONE, false, null, null, "4"));

		ArgumentCaptor<Update> boundaryCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations, org.mockito.Mockito.times(2)).findAndModify(
				any(Query.class), boundaryCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document boundarySet = boundaryCaptor.getAllValues().get(1).getUpdateObject().get("$set", Document.class);
		assertEquals("Gill", boundarySet.getString("currentStriker"));
		assertEquals("Rohit", boundarySet.getString("currentNonStriker"));
	}

	@Test
	void overCompletionSwapsEndsAndWicketPreservesSurvivingBatter() {
		Match match = new Match("India", "Australia", "MCG", MatchType.T20);
		match.setId("m-over");
		match.setStatus(MatchStatus.LIVE);
		match.setTeamAOvers(0.5);
		match.setCurrentStriker("Rohit");
		match.setCurrentNonStriker("Gill");

		when(matchRepository.findById("m-over")).thenReturn(Optional.of(match));
		when(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("m-over"))
				.thenReturn(Optional.of(ballWithSequence(5L)));
		when(ballRepository.save(any(Ball.class))).thenAnswer(inv -> {
			Ball b = inv.getArgument(0);
			b.setId("b-over");
			return b;
		});
		when(mongoOperations.findAndModify(
				any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Match.class)))
				.thenReturn(match);

		// Dot ball on 0.5 -> 1.0 swaps ends
		scoringService.recordDelivery("m-over",
				new RecordDeliveryRequest("Rohit", "Gill", "Starc", 0, 0, ExtraType.NONE, false, null, null, "Dot"));

		ArgumentCaptor<Update> overCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations).findAndModify(
				any(Query.class), overCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document overSet = overCaptor.getValue().getUpdateObject().get("$set", Document.class);
		assertEquals("Gill", overSet.getString("currentStriker"));
		assertEquals("Rohit", overSet.getString("currentNonStriker"));

		// Striker wicket mid-over removes striker and preserves non-striker
		match.setTeamAOvers(1.1);
		scoringService.recordDelivery("m-over",
				new RecordDeliveryRequest("Gill", "Rohit", "Cummins", 0, 0, ExtraType.NONE, true, "CAUGHT", "Gill", "Out"));

		ArgumentCaptor<Update> wicketCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations, org.mockito.Mockito.times(2)).findAndModify(
				any(Query.class), wicketCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document wicketSet = wicketCaptor.getAllValues().get(1).getUpdateObject().get("$set", Document.class);
		assertEquals(null, wicketSet.getString("currentStriker"));
		assertEquals("Rohit", wicketSet.getString("currentNonStriker"));
	}

	@Test
	void rejectsSameBowlerBowlingConsecutiveOversAndClearsBowlerOnOverCompletion() {
		Match newOverMatch = new Match("India", "Australia", "MCG", MatchType.T20);
		newOverMatch.setId("m-bowler");
		newOverMatch.setStatus(MatchStatus.LIVE);
		newOverMatch.setTeamAOvers(1.0);
		newOverMatch.setCurrentBowler(null);
		newOverMatch.setLastCompletedOverBowler("Starc");

		when(matchRepository.findById("m-bowler")).thenReturn(Optional.of(newOverMatch));

		assertThrows(InvalidDeliveryException.class, () -> scoringService.recordDelivery("m-bowler",
				new RecordDeliveryRequest("Rohit", "Gill", "Starc", 0, 0, ExtraType.NONE, false, null, null, "Dot")));
		verify(ballRepository, never()).save(any());

		// Completing over 0.5 -> 1.0 sets lastCompletedOverBowler and clears currentBowler
		Match endOfOverMatch = new Match("India", "Australia", "MCG", MatchType.T20);
		endOfOverMatch.setId("m-bowler-end");
		endOfOverMatch.setStatus(MatchStatus.LIVE);
		endOfOverMatch.setTeamAOvers(0.5);
		endOfOverMatch.setCurrentBowler("Starc");

		when(matchRepository.findById("m-bowler-end")).thenReturn(Optional.of(endOfOverMatch));
		when(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("m-bowler-end"))
				.thenReturn(Optional.of(ballWithSequence(5L)));
		when(ballRepository.save(any(Ball.class))).thenAnswer(inv -> {
			Ball b = inv.getArgument(0);
			b.setId("b-6");
			return b;
		});
		when(mongoOperations.findAndModify(
				any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Match.class)))
				.thenReturn(endOfOverMatch);

		scoringService.recordDelivery("m-bowler-end",
				new RecordDeliveryRequest("Rohit", "Gill", "Starc", 1, 0, ExtraType.NONE, false, null, null, "1"));

		ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations).findAndModify(
				any(Query.class), updateCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document setDoc = updateCaptor.getValue().getUpdateObject().get("$set", Document.class);
		assertEquals(null, setDoc.getString("currentBowler"));
		assertEquals("Starc", setDoc.getString("lastCompletedOverBowler"));
	}

	@Test
	void firstInningsEndsOnTenthWicketAndTransitionsToSecondInningsWithTarget() {
		Match match = new Match("India", "Australia", "Wankhede", MatchType.T20);
		match.setId("m-allout");
		match.setStatus(MatchStatus.LIVE);
		match.setTeamAScore(149);
		match.setTeamAWickets(9);
		match.setTeamAOvers(17.2);
		match.setCurrentStriker("Siraj");
		match.setCurrentNonStriker("Bumrah");
		match.setCurrentBowler("Starc");

		when(matchRepository.findById("m-allout")).thenReturn(Optional.of(match));
		when(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("m-allout"))
				.thenReturn(Optional.of(ballWithSequence(104L)));
		when(ballRepository.save(any(Ball.class))).thenAnswer(inv -> {
			Ball b = inv.getArgument(0);
			b.setId("b-105");
			return b;
		});
		when(mongoOperations.findAndModify(
				any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Match.class)))
				.thenReturn(match);

		scoringService.recordDelivery("m-allout",
				new RecordDeliveryRequest("Siraj", "Bumrah", "Starc", 0, 0, ExtraType.NONE, true, "BOWLED", "Siraj", "All out"));

		ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations).findAndModify(
				any(Query.class), updateCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document setDoc = updateCaptor.getValue().getUpdateObject().get("$set", Document.class);
		assertEquals(2, setDoc.getInteger("currentInnings"));
		assertEquals(150, setDoc.getInteger("targetScore"));
		assertEquals(null, setDoc.getString("currentStriker"));
		assertEquals(null, setDoc.getString("currentNonStriker"));
		assertEquals(null, setDoc.getString("currentBowler"));
		assertEquals(null, setDoc.getString("lastCompletedOverBowler"));
	}

	@Test
	void testMatchEndsAsDrawWhenFourthInningsAllOutAboveTargetOrLevelWithoutChase() {
		Match testMatch = new Match("India", "England", "Lord's", MatchType.TEST);
		testMatch.setId("m-test-tie");
		testMatch.setStatus(MatchStatus.LIVE);
		testMatch.setCurrentInnings(4);
		testMatch.setTeamAScore(250);
		testMatch.setTeamBScore(250);
		testMatch.setTeamBWickets(9);
		testMatch.setTeamBOvers(75.0);
		testMatch.setTargetScore(251);

		when(matchRepository.findById("m-test-tie")).thenReturn(Optional.of(testMatch));
		when(ballRepository.findTopByMatchIdOrderBySequenceNumberDesc("m-test-tie")).thenReturn(Optional.empty());
		when(ballRepository.save(any(Ball.class))).thenAnswer(inv -> {
			Ball b = inv.getArgument(0);
			b.setId("b-test");
			return b;
		});
		when(mongoOperations.findAndModify(
				any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(Match.class)))
				.thenReturn(testMatch);

		scoringService.recordDelivery("m-test-tie",
				new RecordDeliveryRequest("Leach", "Anderson", "Bumrah", 0, 0, ExtraType.NONE, true, "LBW", "Leach", "Out"));

		ArgumentCaptor<Update> updateCaptor = ArgumentCaptor.forClass(Update.class);
		verify(mongoOperations).findAndModify(
				any(Query.class), updateCaptor.capture(), any(FindAndModifyOptions.class), eq(Match.class));
		Document setDoc = updateCaptor.getValue().getUpdateObject().get("$set", Document.class);
		assertEquals(MatchStatus.COMPLETED, setDoc.get("status"));
		assertEquals("Match tied", setDoc.getString("result"));
	}

	private static Ball ballWithSequence(long seq) {
		Ball ball = new Ball("m", 1, 0, 1, seq, "Bat", "Bowl");
		return ball;
	}
}
