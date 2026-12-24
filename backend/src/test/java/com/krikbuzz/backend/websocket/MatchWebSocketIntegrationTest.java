package com.krikbuzz.backend.websocket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.krikbuzz.backend.dto.MatchUpdateEvent;
import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.service.ScoringService;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

/**
 * End-to-end WebSocket integration test verifying real-time {@link MatchUpdateEvent} broadcasts
 * when a delivery is recorded via {@link ScoringService}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MatchWebSocketIntegrationTest {

	@LocalServerPort
	private int port;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private BallRepository ballRepository;

	@Autowired
	private ScoringService scoringService;

	@Autowired
	private ObjectMapper objectMapper;

	private String createdMatchId;

	@AfterEach
	void cleanUp() {
		if (createdMatchId != null) {
			ballRepository.deleteAll(ballRepository.findByMatchIdOrderBySequenceNumberAsc(createdMatchId));
			matchRepository.deleteById(createdMatchId);
			createdMatchId = null;
		}
	}

	@Test
	void recordingDeliveryBroadcastsMatchUpdateEventOverWebSocket() throws Exception {
		Match match = matchRepository.save(new Match("India", "Australia", "Wankhede", MatchType.T20));
		createdMatchId = match.getId();

		BlockingQueue<String> receivedMessages = new LinkedBlockingQueue<>();
		StandardWebSocketClient client = new StandardWebSocketClient();
		String wsUrl = "ws://localhost:" + port + "/ws/matches/" + createdMatchId;

		WebSocketSession session = client.execute(new TextWebSocketHandler() {
			@Override
			protected void handleTextMessage(WebSocketSession session, TextMessage message) {
				receivedMessages.offer(message.getPayload());
			}
		}, wsUrl).get(5, TimeUnit.SECONDS);

		assertTrue(session.isOpen());

		scoringService.recordDelivery(
				createdMatchId,
				new RecordDeliveryRequest("Rohit Sharma", "Mitchell Starc", 6, 0, ExtraType.NONE, false, null, "Six!"));

		String payload = receivedMessages.poll(5, TimeUnit.SECONDS);
		session.close();

		assertNotNull(payload, "Expected WebSocket update message");
		MatchUpdateEvent event = objectMapper.readValue(payload, MatchUpdateEvent.class);
		assertEquals(createdMatchId, event.matchId());
		assertEquals(1, event.innings());
		assertEquals(MatchStatus.LIVE, event.status());
		assertEquals(6, event.teamAScore());
		assertEquals(0, event.teamAWickets());
		assertEquals(0.1, event.teamAOvers());
		assertEquals(1L, event.delivery().sequenceNumber());
		assertEquals("Rohit Sharma", event.delivery().batsman());
	}
}
