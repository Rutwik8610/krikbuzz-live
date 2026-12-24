package com.krikbuzz.backend.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.MatchUpdateEvent;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.MatchStatus;
import java.net.URI;
import java.time.Instant;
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

	private static WebSocketSession mockSession(String id, String path, boolean open) {
		WebSocketSession session = mock(WebSocketSession.class);
		when(session.getId()).thenReturn(id);
		when(session.getUri()).thenReturn(URI.create("ws://localhost:8080" + path));
		when(session.isOpen()).thenReturn(open);
		return session;
	}
}
