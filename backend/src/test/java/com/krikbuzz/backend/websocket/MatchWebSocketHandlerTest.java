package com.krikbuzz.backend.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.MatchUpdateEvent;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

/**
 * Unit tests for {@link MatchWebSocketHandler}.
 */
class MatchWebSocketHandlerTest {

	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void broadcastsMatchUpdateOnlyToSubscribersOfMatchingMatchId() throws Exception {
		MatchWebSocketHandler handler = new MatchWebSocketHandler(objectMapper);

		WebSocketSession match1Session = mockSession("s-1", "/ws/matches/match-1", true);
		WebSocketSession match2Session = mockSession("s-2", "/ws/matches/match-2", true);

		handler.afterConnectionEstablished(match1Session);
		handler.afterConnectionEstablished(match2Session);

		assertEquals(1, handler.getActiveSessionCount("match-1"));
		assertEquals(1, handler.getActiveSessionCount("match-2"));

		BallResponse delivery = new BallResponse(
				"b-1", "match-1", 1, 0, 1, 1L, "Rohit", "Starc", 4, 0,
				ExtraType.NONE, false, null, "Four!", Instant.now());
		MatchUpdateEvent event = new MatchUpdateEvent(
				"match-1", 1, MatchStatus.LIVE, delivery, 4, 0, 0.1, 0, 0, 0.0, Instant.now());

		handler.publishMatchUpdate(event);

		verify(match1Session).sendMessage(any(TextMessage.class));
		verify(match2Session, never()).sendMessage(any(TextMessage.class));

		handler.afterConnectionClosed(match1Session, CloseStatus.NORMAL);
		assertEquals(0, handler.getActiveSessionCount("match-1"));
	}

	@Test
	void extractMatchIdParsesPathSafely() {
		assertEquals("demo", MatchWebSocketHandler.extractMatchId(URI.create("ws://localhost:8080/ws/matches/demo")));
		assertNull(MatchWebSocketHandler.extractMatchId(URI.create("ws://localhost:8080/ws/matches/")));
		assertNull(MatchWebSocketHandler.extractMatchId(null));
	}

	@Test
	void extractLastSeqHandlesValidInvalidAndMissingValuesSafely() {
		assertEquals(5L, MatchWebSocketHandler.extractLastSeq(
				URI.create("ws://localhost:8080/ws/matches/demo?lastSeq=5")));
		assertEquals(0L, MatchWebSocketHandler.extractLastSeq(
				URI.create("ws://localhost:8080/ws/matches/demo?lastSeq=0")));
		assertNull(MatchWebSocketHandler.extractLastSeq(
				URI.create("ws://localhost:8080/ws/matches/demo?lastSeq=-1")));
		assertNull(MatchWebSocketHandler.extractLastSeq(
				URI.create("ws://localhost:8080/ws/matches/demo?lastSeq=abc")));
		assertNull(MatchWebSocketHandler.extractLastSeq(
				URI.create("ws://localhost:8080/ws/matches/demo")));
	}

	@Test
	void reconnectWithLastSeqReplaysMissedDeliveriesInOrder() throws Exception {
		MatchRepository matchRepo = mock(MatchRepository.class);
		BallRepository ballRepo = mock(BallRepository.class);
		MatchWebSocketHandler handler = new MatchWebSocketHandler(objectMapper, matchRepo, ballRepo);

		Match match = new Match("India", "Australia", "MCG", MatchType.T20);
		match.setId("m-1");
		match.setStatus(MatchStatus.LIVE);

		Ball b2 = new Ball("m-1", 1, 0, 2, 2L, "Rohit", "Starc");
		b2.setId("b-2");
		Ball b3 = new Ball("m-1", 1, 0, 3, 3L, "Rohit", "Starc");
		b3.setId("b-3");

		when(matchRepo.findById("m-1")).thenReturn(Optional.of(match));
		when(ballRepo.findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc("m-1", 1L))
				.thenReturn(List.of(b2, b3));

		WebSocketSession session = mockSession("s-replay", "/ws/matches/m-1?lastSeq=1", true);
		handler.afterConnectionEstablished(session);

		verify(session, times(2)).sendMessage(any(TextMessage.class));
	}

	private static WebSocketSession mockSession(String id, String path, boolean open) {
		WebSocketSession session = mock(WebSocketSession.class);
		when(session.getId()).thenReturn(id);
		when(session.getUri()).thenReturn(URI.create("ws://localhost:8080" + path));
		when(session.isOpen()).thenReturn(open);
		return session;
	}
}
