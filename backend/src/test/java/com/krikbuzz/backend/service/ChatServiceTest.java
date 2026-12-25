package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.dto.SendChatMessageRequest;
import com.krikbuzz.backend.exception.AiProviderException;
import com.krikbuzz.backend.exception.ChatModerationException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.exception.TooManyRequestsException;
import com.krikbuzz.backend.model.ChatMessage;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.model.UserRole;
import com.krikbuzz.backend.repository.ChatMessageRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.websocket.MatchUpdatePublisher;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

/**
 * Unit tests for {@link ChatService}.
 */
@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

	@Mock
	private ChatMessageRepository chatMessageRepository;

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private MatchUpdatePublisher matchUpdatePublisher;

	@Mock
	private LlmClient llmClient;

	@InjectMocks
	private ChatService chatService;

	@Test
	void sendMessagePersistsAndBroadcastsUsingAuthenticatedUser() {
		User user = new User("rohit_fan", "rohit@krikbuzz.local", "$2a$10$hash", UserRole.FAN);
		user.setId("u-1");

		when(matchRepository.existsById("m-1")).thenReturn(true);
		when(userRepository.findByEmail("rohit@krikbuzz.local")).thenReturn(Optional.of(user));
		when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> {
			ChatMessage msg = inv.getArgument(0);
			msg.setId("c-1");
			return msg;
		});

		ChatMessageResponse response = chatService.sendMessage(
				"m-1", "rohit@krikbuzz.local", new SendChatMessageRequest("What a six!   "));

		assertEquals("c-1", response.id());
		assertEquals("u-1", response.senderId());
		assertEquals("rohit_fan", response.username());
		assertEquals("What a six!", response.content());
		verify(matchUpdatePublisher).publishChatMessage(eq("m-1"), any(ChatMessageResponse.class));
	}

	@Test
	void sendMessageRejectsLinksAndBlockedTerms() {
		User user = new User("fan1", "fan1@krikbuzz.local", "$2a$10$hash", UserRole.FAN);
		user.setId("u-mod");
		when(matchRepository.existsById("m-1")).thenReturn(true);
		when(userRepository.findByEmail("fan1@krikbuzz.local")).thenReturn(Optional.of(user));

		assertThrows(ChatModerationException.class, () -> chatService.sendMessage(
				"m-1", "fan1@krikbuzz.local", new SendChatMessageRequest("Check https://evil.example")));
		assertThrows(ChatModerationException.class, () -> chatService.sendMessage(
				"m-1", "fan1@krikbuzz.local", new SendChatMessageRequest("This is a scam")));
	}

	@Test
	void aiModerationBlocksAbuseAllowsValidChatAndFailsOpenOnProviderError() {
		User user = new User("fan2", "fan2@krikbuzz.local", "$2a$10$hash", UserRole.FAN);
		user.setId("u-ai");
		when(matchRepository.existsById("m-1")).thenReturn(true);
		when(userRepository.findByEmail("fan2@krikbuzz.local")).thenReturn(Optional.of(user));
		when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> inv.getArgument(0));

		when(llmClient.generateAnswer(anyString(), anyString())).thenReturn("BLOCK: harassment");
		assertThrows(ChatModerationException.class, () -> chatService.sendMessage(
				"m-1", "fan2@krikbuzz.local", new SendChatMessageRequest("hostile message")));

		when(llmClient.generateAnswer(anyString(), anyString())).thenReturn("ALLOW");
		ChatMessageResponse allowed = chatService.sendMessage(
				"m-1", "fan2@krikbuzz.local", new SendChatMessageRequest("Great bowling spell!"));
		assertEquals("Great bowling spell!", allowed.content());

		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenThrow(new AiProviderException("Provider down"));
		ChatMessageResponse fallbackAllowed = chatService.sendMessage(
				"m-1", "fan2@krikbuzz.local", new SendChatMessageRequest("What a match!"));
		assertEquals("What a match!", fallbackAllowed.content());
	}

	@Test
	void sendMessageEnforcesDuplicateAndRateLimitSpamProtection() {
		User user = new User("spammer", "spam@krikbuzz.local", "$2a$10$hash", UserRole.FAN);
		user.setId("u-spam");
		when(matchRepository.existsById("m-1")).thenReturn(true);
		when(userRepository.findByEmail("spam@krikbuzz.local")).thenReturn(Optional.of(user));
		when(chatMessageRepository.save(any(ChatMessage.class))).thenAnswer(inv -> inv.getArgument(0));

		chatService.sendMessage("m-1", "spam@krikbuzz.local", new SendChatMessageRequest("Go India!"));
		assertThrows(TooManyRequestsException.class, () -> chatService.sendMessage(
				"m-1", "spam@krikbuzz.local", new SendChatMessageRequest("Go India!")));

		for (int i = 0; i < 4; i++) {
			chatService.sendMessage("m-1", "spam@krikbuzz.local", new SendChatMessageRequest("Message " + i));
		}
		assertThrows(TooManyRequestsException.class, () -> chatService.sendMessage(
				"m-1", "spam@krikbuzz.local", new SendChatMessageRequest("One too many")));
	}

	@Test
	void getChatHistoryReturnsChronologicalMessagesAndValidatesMatchExists() {
		when(matchRepository.existsById("missing")).thenReturn(false);
		assertThrows(MatchNotFoundException.class, () -> chatService.getChatHistory("missing"));

		ChatMessage newer = new ChatMessage("m-1", "u-1", "fan1", "Second");
		newer.setCreatedAt(Instant.now());
		ChatMessage older = new ChatMessage("m-1", "u-2", "fan2", "First");
		older.setCreatedAt(Instant.now().minusSeconds(30));

		when(matchRepository.existsById("m-1")).thenReturn(true);
		when(chatMessageRepository.findByMatchIdOrderByCreatedAtDesc(eq("m-1"), any(Pageable.class)))
				.thenReturn(List.of(newer, older));

		List<ChatMessageResponse> history = chatService.getChatHistory("m-1");
		assertEquals(2, history.size());
		assertEquals("First", history.get(0).content());
		assertEquals("Second", history.get(1).content());
	}
}
