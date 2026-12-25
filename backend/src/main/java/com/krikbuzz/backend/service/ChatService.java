package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.dto.SendChatMessageRequest;
import com.krikbuzz.backend.exception.ChatModerationException;
import com.krikbuzz.backend.exception.InvalidCredentialsException;
import com.krikbuzz.backend.exception.InvalidDeliveryException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.exception.TooManyRequestsException;
import com.krikbuzz.backend.model.ChatMessage;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.repository.ChatMessageRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.websocket.MatchUpdatePublisher;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/**
 * Service handling fan chat persistence, moderation, spam protection, and WebSocket broadcasting.
 */
@Service
public class ChatService {

	private static final Logger log = LoggerFactory.getLogger(ChatService.class);

	private static final int MAX_HISTORY_SIZE = 100;
	private static final int MAX_MESSAGES_PER_WINDOW = 5;
	private static final Duration RATE_LIMIT_WINDOW = Duration.ofSeconds(10);
	private static final Duration DUPLICATE_COOLDOWN = Duration.ofSeconds(5);
	private static final Pattern URL_PATTERN = Pattern.compile("https?://\\S+", Pattern.CASE_INSENSITIVE);
	private static final Set<String> BLOCKED_TERMS = Set.of("spamlink", "abuse", "scam");
	private static final String MODERATION_SYSTEM_PROMPT = """
			You are a moderator for a live cricket fan chat.
			Reply with ONLY "ALLOW" or "BLOCK: <short reason>".
			Normal cricket banter, excitement, cheering, and criticism of players/shots are ALLOWED.
			Reply BLOCK ONLY if the message contains hate speech, slurs, harassment, threats, or explicit sexual abuse.
			If uncertain, reply ALLOW.
			""";

	private final ChatMessageRepository chatMessageRepository;
	private final MatchRepository matchRepository;
	private final UserRepository userRepository;
	private final MatchUpdatePublisher matchUpdatePublisher;
	private final LlmClient llmClient;

	private final ConcurrentHashMap<String, Deque<Instant>> recentTimestampsByUser = new ConcurrentHashMap<>();
	private final ConcurrentHashMap<String, LastMessageRecord> lastMessageByUser = new ConcurrentHashMap<>();

	public ChatService(
			ChatMessageRepository chatMessageRepository,
			MatchRepository matchRepository,
			UserRepository userRepository,
			MatchUpdatePublisher matchUpdatePublisher) {
		this(chatMessageRepository, matchRepository, userRepository, matchUpdatePublisher, null);
	}

	@Autowired
	public ChatService(
			ChatMessageRepository chatMessageRepository,
			MatchRepository matchRepository,
			UserRepository userRepository,
			MatchUpdatePublisher matchUpdatePublisher,
			LlmClient llmClient) {
		this.chatMessageRepository = chatMessageRepository;
		this.matchRepository = matchRepository;
		this.userRepository = userRepository;
		this.matchUpdatePublisher = matchUpdatePublisher;
		this.llmClient = llmClient;
	}

	public List<ChatMessageResponse> getChatHistory(String matchId) {
		if (!matchRepository.existsById(matchId)) {
			throw new MatchNotFoundException("Match not found with id: " + matchId);
		}
		List<ChatMessage> recentDesc = new ArrayList<>(
				chatMessageRepository.findByMatchIdOrderByCreatedAtDesc(
						matchId, PageRequest.of(0, MAX_HISTORY_SIZE)));
		Collections.reverse(recentDesc);
		return recentDesc.stream().map(ChatMessageResponse::from).toList();
	}

	public ChatMessageResponse sendMessage(
			String matchId,
			String authenticatedEmail,
			SendChatMessageRequest request) {
		if (!matchRepository.existsById(matchId)) {
			throw new MatchNotFoundException("Match not found with id: " + matchId);
		}

		String normalizedEmail = authenticatedEmail == null
				? ""
				: authenticatedEmail.trim().toLowerCase(Locale.ROOT);
		User sender = userRepository.findByEmail(normalizedEmail)
				.orElseThrow(() -> new InvalidCredentialsException("Authenticated user not found"));

		String cleanedContent = sanitizeAndModerate(request.content());
		runAiModeration(cleanedContent);
		enforceSpamProtection(sender.getId(), cleanedContent);

		ChatMessage saved = chatMessageRepository.save(
				new ChatMessage(matchId, sender.getId(), sender.getUsername(), cleanedContent));
		ChatMessageResponse response = ChatMessageResponse.from(saved);

		matchUpdatePublisher.publishChatMessage(matchId, response);
		return response;
	}

	private static String sanitizeAndModerate(String rawContent) {
		if (rawContent == null) {
			throw new InvalidDeliveryException("Message content is required");
		}
		String collapsed = rawContent.trim().replaceAll("\\s+", " ");
		if (collapsed.isEmpty()) {
			throw new InvalidDeliveryException("Message content cannot be blank");
		}
		if (collapsed.length() > 300) {
			throw new InvalidDeliveryException("Message must not exceed 300 characters");
		}
		if (URL_PATTERN.matcher(collapsed).find()) {
			throw new ChatModerationException("Links are not allowed in fan chat");
		}

		String lower = collapsed.toLowerCase(Locale.ROOT);
		for (String term : BLOCKED_TERMS) {
			if (lower.contains(term)) {
				throw new ChatModerationException("Message blocked by chat moderation");
			}
		}
		return collapsed;
	}

	private void runAiModeration(String cleanedContent) {
		if (llmClient == null) {
			return;
		}
		try {
			String verdict = llmClient.generateAnswer(
					MODERATION_SYSTEM_PROMPT,
					"FAN_MESSAGE: " + cleanedContent);
			if (verdict != null && verdict.trim().toUpperCase(Locale.ROOT).startsWith("BLOCK")) {
				throw new ChatModerationException("Message blocked by AI chat moderation");
			}
		} catch (ChatModerationException ex) {
			throw ex;
		} catch (Exception ex) {
			log.debug("AI chat moderation unavailable; allowing message: {}", ex.getMessage());
		}
	}

	private void enforceSpamProtection(String userId, String content) {
		Instant now = Instant.now();
		Deque<Instant> timestamps = recentTimestampsByUser.computeIfAbsent(userId, id -> new ArrayDeque<>());

		synchronized (timestamps) {
			while (!timestamps.isEmpty() && Duration.between(timestamps.peekFirst(), now).compareTo(RATE_LIMIT_WINDOW) > 0) {
				timestamps.pollFirst();
			}
			if (timestamps.size() >= MAX_MESSAGES_PER_WINDOW) {
				throw new TooManyRequestsException("Too many messages sent. Please wait a few seconds.");
			}

			LastMessageRecord previous = lastMessageByUser.get(userId);
			if (previous != null
					&& previous.content().equalsIgnoreCase(content)
					&& Duration.between(previous.sentAt(), now).compareTo(DUPLICATE_COOLDOWN) <= 0) {
				throw new TooManyRequestsException("Duplicate message detected. Please avoid spamming.");
			}

			timestamps.addLast(now);
			lastMessageByUser.put(userId, new LastMessageRecord(content, now));
		}
	}

	private record LastMessageRecord(String content, Instant sentAt) {
	}
}
