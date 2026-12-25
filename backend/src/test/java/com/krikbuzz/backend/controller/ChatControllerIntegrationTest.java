package com.krikbuzz.backend.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.dto.ChatWebSocketEvent;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.ChatMessageRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.security.JwtService;
import com.krikbuzz.backend.service.LlmClient;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.ObjectMapper;

/**
 * Integration tests for {@code /api/matches/{matchId}/chat} persistence, auth, and WebSocket delivery.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class ChatControllerIntegrationTest {

	@LocalServerPort
	private int port;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private ChatMessageRepository chatMessageRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JwtService jwtService;

	@Autowired
	private ObjectMapper objectMapper;

	@MockitoBean
	private LlmClient llmClient;

	private String createdMatchId;
	private String createdUserId;

	@AfterEach
	void cleanUp() {
		if (createdMatchId != null) {
			chatMessageRepository.deleteAll(
					chatMessageRepository.findByMatchIdOrderByCreatedAtDesc(
							createdMatchId, PageRequest.of(0, 100)));
			matchRepository.deleteById(createdMatchId);
			createdMatchId = null;
		}
		if (createdUserId != null) {
			userRepository.deleteById(createdUserId);
			createdUserId = null;
		}
	}

	@Test
	void authenticatedFanCanSendChatMessagePersistedAndBroadcastOverWebSocket() throws Exception {
		Match match = matchRepository.save(new Match("India", "Australia", "Wankhede", MatchType.T20));
		createdMatchId = match.getId();

		User fan = userRepository.save(new User(
				"chat_fan", "chat-" + UUID.randomUUID() + "@krikbuzz.local",
				passwordEncoder.encode("Pass1234!"), UserRole.FAN));
		createdUserId = fan.getId();
		String fanToken = jwtService.generateToken(fan);
		when(llmClient.generateAnswer(anyString(), anyString())).thenReturn("ALLOW");

		// Unauthenticated POST rejected with 401
		mockMvc.perform(post("/api/matches/{matchId}/chat", createdMatchId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\": \"Hello!\"}"))
				.andExpect(status().isUnauthorized());

		// Connect WebSocket subscriber to the match channel
		BlockingQueue<String> wsMessages = new LinkedBlockingQueue<>();
		StandardWebSocketClient client = new StandardWebSocketClient();
		WebSocketSession session = client.execute(new TextWebSocketHandler() {
			@Override
			protected void handleTextMessage(WebSocketSession session, TextMessage message) {
				wsMessages.offer(message.getPayload());
			}
		}, "ws://localhost:" + port + "/ws/matches/" + createdMatchId).get(5, TimeUnit.SECONDS);

		// Even if client sends spoofed username/senderId in JSON, server uses JWT identity
		String body = """
				{
				  "senderId": "spoofed-id",
				  "username": "impersonator",
				  "content": "What a thriller!"
				}
				""";

		mockMvc.perform(post("/api/matches/{matchId}/chat", createdMatchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.senderId").value(createdUserId))
				.andExpect(jsonPath("$.username").value("chat_fan"))
				.andExpect(jsonPath("$.content").value("What a thriller!"));

		String wsPayload = wsMessages.poll(5, TimeUnit.SECONDS);
		session.close();

		assertNotNull(wsPayload);
		ChatWebSocketEvent event = objectMapper.readValue(wsPayload, ChatWebSocketEvent.class);
		assertEquals("CHAT_MESSAGE", event.eventType());
		assertEquals("chat_fan", event.message().username());
		assertEquals("What a thriller!", event.message().content());

		// Public GET retrieves persisted chat history
		mockMvc.perform(get("/api/matches/{matchId}/chat", createdMatchId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].username").value("chat_fan"))
				.andExpect(jsonPath("$[0].content").value("What a thriller!"));

		// Blank message -> 400
		mockMvc.perform(post("/api/matches/{matchId}/chat", createdMatchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\": \"   \"}"))
				.andExpect(status().isBadRequest());

		// Moderated message -> 422
		mockMvc.perform(post("/api/matches/{matchId}/chat", createdMatchId)
						.header(HttpHeaders.AUTHORIZATION, "Bearer " + fanToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"content\": \"This is a scam link\"}"))
				.andExpect(status().is(422));
	}
}
