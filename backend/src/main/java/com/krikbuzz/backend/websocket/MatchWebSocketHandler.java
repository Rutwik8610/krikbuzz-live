package com.krikbuzz.backend.websocket;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.dto.ChatWebSocketEvent;
import com.krikbuzz.backend.dto.CommentaryResponse;
import com.krikbuzz.backend.dto.CommentaryWebSocketEvent;
import com.krikbuzz.backend.dto.InningsSummaryResponse;
import com.krikbuzz.backend.dto.InningsSummaryWebSocketEvent;
import com.krikbuzz.backend.dto.MatchUpdateEvent;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * WebSocket handler managing per-match subscriptions on {@code /ws/matches/{matchId}}
 * and broadcasting {@link MatchUpdateEvent} payloads as JSON text frames.
 */
@Component
public class MatchWebSocketHandler extends TextWebSocketHandler implements MatchUpdatePublisher {

	private static final Logger log = LoggerFactory.getLogger(MatchWebSocketHandler.class);

	private final ObjectMapper objectMapper;
	private final MatchRepository matchRepository;
	private final BallRepository ballRepository;
	private final ConcurrentHashMap<String, Set<WebSocketSession>> sessionsByMatch = new ConcurrentHashMap<>();

	public MatchWebSocketHandler(ObjectMapper objectMapper) {
		this(objectMapper, null, null);
	}

	@Autowired
	public MatchWebSocketHandler(
			ObjectMapper objectMapper,
			MatchRepository matchRepository,
			BallRepository ballRepository) {
		this.objectMapper = objectMapper;
		this.matchRepository = matchRepository;
		this.ballRepository = ballRepository;
	}

	@Override
	public void afterConnectionEstablished(WebSocketSession session) throws Exception {
		String matchId = extractMatchId(session.getUri());
		if (matchId == null || matchId.isBlank()) {
			session.close(CloseStatus.BAD_DATA);
			return;
		}
		sessionsByMatch.computeIfAbsent(matchId, id -> ConcurrentHashMap.newKeySet()).add(session);
		log.debug("WebSocket connected for match {} (session={})", matchId, session.getId());

		Long lastSeq = extractLastSeq(session.getUri());
		if (lastSeq != null) {
			replayMissedDeliveries(session, matchId, lastSeq);
		}
	}

	@Override
	protected void handleTextMessage(WebSocketSession session, TextMessage message) {
		String matchId = extractMatchId(session.getUri());
		if (matchId == null || matchId.isBlank() || message == null) {
			return;
		}
		try {
			JsonNode node = objectMapper.readTree(message.getPayload());
			if (node != null && node.has("lastSeq") && node.get("lastSeq").isIntegralNumber()) {
				long lastSeq = node.get("lastSeq").asLong();
				if (lastSeq >= 0) {
					replayMissedDeliveries(session, matchId, lastSeq);
				}
			}
		} catch (Exception ex) {
			log.debug("Ignoring invalid WebSocket client message on session {}: {}",
					session.getId(), ex.getMessage());
		}
	}

	private void replayMissedDeliveries(WebSocketSession session, String matchId, long lastSeq) {
		if (matchRepository == null || ballRepository == null || lastSeq < 0) {
			return;
		}
		Match match = matchRepository.findById(matchId).orElse(null);
		if (match == null) {
			return;
		}
		List<Ball> missed = ballRepository
				.findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(matchId, lastSeq);
		if (missed.isEmpty()) {
			return;
		}
		synchronized (session) {
			if (!session.isOpen()) {
				return;
			}
			for (Ball ball : missed) {
				try {
					MatchUpdateEvent event = MatchUpdateEvent.from(match, BallResponse.from(ball));
					String payload = objectMapper.writeValueAsString(event);
					session.sendMessage(new TextMessage(payload));
				} catch (Exception ex) {
					log.warn("Failed replaying delivery seq={} to session {} for match {}",
							ball.getSequenceNumber(), session.getId(), matchId, ex);
					break;
				}
			}
		}
	}

	static Long extractLastSeq(URI uri) {
		if (uri == null || uri.getQuery() == null || uri.getQuery().isBlank()) {
			return null;
		}
		for (String pair : uri.getQuery().split("&")) {
			int idx = pair.indexOf('=');
			if (idx <= 0) {
				continue;
			}
			String key = pair.substring(0, idx);
			String value = pair.substring(idx + 1);
			if ("lastSeq".equals(key)) {
				try {
					long parsed = Long.parseLong(value);
					return parsed >= 0 ? parsed : null;
				} catch (NumberFormatException ex) {
					return null;
				}
			}
		}
		return null;
	}

	@Override
	public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
		removeSession(session);
	}

	@Override
	public void handleTransportError(WebSocketSession session, Throwable exception) {
		log.warn("WebSocket transport error for session {}", session.getId(), exception);
		removeSession(session);
	}

	@Override
	public void publishMatchUpdate(MatchUpdateEvent event) {
		if (event == null || event.matchId() == null) {
			return;
		}
		broadcast(event.matchId(), event);
	}

	@Override
	public void publishChatMessage(String matchId, ChatMessageResponse message) {
		if (matchId == null || message == null) {
			return;
		}
		broadcast(matchId, ChatWebSocketEvent.of(message));
	}

	@Override
	public void publishCommentary(String matchId, CommentaryResponse commentary) {
		if (matchId == null || commentary == null) {
			return;
		}
		broadcast(matchId, CommentaryWebSocketEvent.of(commentary));
	}

	@Override
	public void publishInningsSummary(String matchId, InningsSummaryResponse summary) {
		if (matchId == null || summary == null) {
			return;
		}
		broadcast(matchId, InningsSummaryWebSocketEvent.of(summary));
	}

	private void broadcast(String matchId, Object payloadObject) {
		Set<WebSocketSession> sessions = sessionsByMatch.get(matchId);
		if (sessions == null || sessions.isEmpty()) {
			return;
		}

		String payload;
		try {
			payload = objectMapper.writeValueAsString(payloadObject);
		} catch (Exception ex) {
			log.error("Failed to serialize WebSocket event for match {}", matchId, ex);
			return;
		}

		TextMessage message = new TextMessage(payload);
		for (WebSocketSession session : sessions) {
			if (!session.isOpen()) {
				sessions.remove(session);
				continue;
			}
			try {
				synchronized (session) {
					if (session.isOpen()) {
						session.sendMessage(message);
					}
				}
			} catch (IOException ex) {
				log.warn("Failed sending WebSocket update to session {} for match {}",
						session.getId(), matchId, ex);
				sessions.remove(session);
			}
		}
	}

	int getActiveSessionCount(String matchId) {
		Set<WebSocketSession> sessions = sessionsByMatch.get(matchId);
		return sessions == null ? 0 : sessions.size();
	}

	private void removeSession(WebSocketSession session) {
		String matchId = extractMatchId(session.getUri());
		if (matchId == null) {
			return;
		}
		sessionsByMatch.computeIfPresent(matchId, (id, sessions) -> {
			sessions.remove(session);
			return sessions.isEmpty() ? null : sessions;
		});
		log.debug("WebSocket disconnected for match {} (session={})", matchId, session.getId());
	}

	static String extractMatchId(URI uri) {
		if (uri == null || uri.getPath() == null) {
			return null;
		}
		String path = uri.getPath();
		int lastSlash = path.lastIndexOf('/');
		if (lastSlash < 0 || lastSlash == path.length() - 1) {
			return null;
		}
		return path.substring(lastSlash + 1);
	}
}
