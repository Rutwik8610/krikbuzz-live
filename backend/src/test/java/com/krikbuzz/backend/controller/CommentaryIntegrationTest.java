package com.krikbuzz.backend.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.exception.AiProviderException;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.CommentaryRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.service.LlmClient;
import com.krikbuzz.backend.service.ScoringService;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * Integration tests for async live commentary generation, WebSocket broadcasting,
 * fallback resilience when AI fails, and {@code GET /api/matches/{matchId}/commentary}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class CommentaryIntegrationTest {

	@LocalServerPort
	private int port;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private BallRepository ballRepository;

	@Autowired
	private CommentaryRepository commentaryRepository;

	@Autowired
	private ScoringService scoringService;

	@MockitoBean
	private LlmClient llmClient;

	private String createdMatchId;

	@AfterEach
	void cleanUp() {
		if (createdMatchId != null) {
			commentaryRepository.deleteAll(
					commentaryRepository.findByMatchIdOrderBySequenceNumberAsc(createdMatchId));
			ballRepository.deleteAll(ballRepository.findByMatchIdOrderBySequenceNumberAsc(createdMatchId));
			matchRepository.deleteById(createdMatchId);
			createdMatchId = null;
		}
	}

	@Test
	void scoringTriggersCommentaryBroadcastAndContinuesWhenAiFails() throws Exception {
		Match match = matchRepository.save(new Match("India", "Australia", "Wankhede", MatchType.T20));
		createdMatchId = match.getId();

		BlockingQueue<String> wsMessages = new LinkedBlockingQueue<>();
		StandardWebSocketClient client = new StandardWebSocketClient();
		WebSocketSession session = client.execute(new TextWebSocketHandler() {
			@Override
			protected void handleTextMessage(WebSocketSession session, TextMessage message) {
				wsMessages.offer(message.getPayload());
			}
		}, "ws://localhost:" + port + "/ws/matches/" + createdMatchId).get(5, TimeUnit.SECONDS);

		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenReturn("Glorious drive through extra cover for four!");

		scoringService.recordDelivery(createdMatchId, new RecordDeliveryRequest(
				"Rohit Sharma", "Shubman Gill", "Mitchell Starc", 4, 0,
				ExtraType.NONE, false, null, null, null));

		// Expect both MATCH_UPDATE and COMMENTARY_UPDATE over WebSocket
		boolean sawCommentary = false;
		for (int i = 0; i < 4; i++) {
			String msg = wsMessages.poll(5, TimeUnit.SECONDS);
			assertNotNull(msg);
			if (msg.contains("COMMENTARY_UPDATE")) {
				sawCommentary = true;
				assertTrue(msg.contains("Glorious drive through extra cover for four!"));
				break;
			}
		}
		assertTrue(sawCommentary, "Expected COMMENTARY_UPDATE over WebSocket");

		// Now simulate AI provider failure: scoring must still succeed and fallback commentary saved
		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenThrow(new AiProviderException("Provider down"));

		scoringService.recordDelivery(createdMatchId, new RecordDeliveryRequest(
				"Rohit Sharma", "Shubman Gill", "Mitchell Starc", 6, 0,
				ExtraType.NONE, false, null, null, null));

		boolean sawFallback = false;
		for (int i = 0; i < 4; i++) {
			String msg = wsMessages.poll(5, TimeUnit.SECONDS);
			if (msg != null && msg.contains("COMMENTARY_UPDATE") && msg.contains("\"aiGenerated\":false")) {
				sawFallback = true;
				break;
			}
		}
		session.close();
		assertTrue(sawFallback, "Expected fallback COMMENTARY_UPDATE when AI provider fails");

		Match updatedMatch = matchRepository.findById(createdMatchId).orElseThrow();
		assertEquals(10, updatedMatch.getTeamAScore());

		mockMvc.perform(get("/api/matches/{matchId}/commentary", createdMatchId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)))
				.andExpect(jsonPath("$[0].aiGenerated").value(true))
				.andExpect(jsonPath("$[1].aiGenerated").value(false));
	}
}
