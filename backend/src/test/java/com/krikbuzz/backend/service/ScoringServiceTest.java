package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
	}

	private static Ball ballWithSequence(long seq) {
		Ball ball = new Ball("m", 1, 0, 1, seq, "Bat", "Bowl");
		return ball;
	}
}
