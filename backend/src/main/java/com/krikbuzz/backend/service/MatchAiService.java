package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.AskMatchRequest;
import com.krikbuzz.backend.dto.AskMatchResponse;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.exception.TooManyRequestsException;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * AI-powered match Q&A service grounded strictly in persisted MongoDB match and ball data.
 */
@Service
public class MatchAiService {

	private static final int MAX_QUESTIONS_PER_WINDOW = 5;
	private static final Duration RATE_LIMIT_WINDOW = Duration.ofSeconds(30);

	private static final String SYSTEM_PROMPT = """
			You are Krikbuzz Live Match Analyst.
			Answer the user's question concisely using ONLY the provided MATCH_CONTEXT JSON.
			Never invent scores, player statistics, wickets, overs, or match events.
			If the requested information is not present in MATCH_CONTEXT, state clearly that it is not available yet.
			""";

	private final MatchRepository matchRepository;
	private final BallRepository ballRepository;
	private final MatchContextBuilder contextBuilder;
	private final LlmClient llmClient;
	private final String askApiKey;
	private final ConcurrentHashMap<String, Deque<Instant>> requestTimestamps = new ConcurrentHashMap<>();

	public MatchAiService(
			MatchRepository matchRepository,
			BallRepository ballRepository,
			MatchContextBuilder contextBuilder,
			LlmClient llmClient) {
		this(matchRepository, ballRepository, contextBuilder, llmClient, "");
	}

	@Autowired
	public MatchAiService(
			MatchRepository matchRepository,
			BallRepository ballRepository,
			MatchContextBuilder contextBuilder,
			LlmClient llmClient,
			@Value("${app.ai.ask-api-key:}") String askApiKey) {
		this.matchRepository = matchRepository;
		this.ballRepository = ballRepository;
		this.contextBuilder = contextBuilder;
		this.llmClient = llmClient;
		this.askApiKey = askApiKey == null ? "" : askApiKey.trim();
	}

	public AskMatchResponse askMatch(String matchId, String callerKey, AskMatchRequest request) {
		enforceRateLimit(callerKey);

		Match match = matchRepository.findById(matchId)
				.orElseThrow(() -> new MatchNotFoundException("Match not found with id: " + matchId));
		List<Ball> deliveries = ballRepository.findByMatchIdOrderBySequenceNumberAsc(matchId);

		String contextJson = contextBuilder.buildContextJson(match, deliveries);
		String userPrompt = "MATCH_CONTEXT:\n" + contextJson + "\n\nQUESTION:\n" + request.question().trim();

		String answer = (!askApiKey.isEmpty() && llmClient instanceof HttpLlmClient httpClient)
				? httpClient.generateAnswerWithKey(SYSTEM_PROMPT, userPrompt, askApiKey)
				: llmClient.generateAnswer(SYSTEM_PROMPT, userPrompt);

		return new AskMatchResponse(
				matchId,
				request.question().trim(),
				answer,
				llmClient.getProviderName(),
				llmClient.getModelName(),
				Instant.now());
	}

	private void enforceRateLimit(String callerKey) {
		String key = (callerKey == null || callerKey.isBlank()) ? "anonymous" : callerKey;
		Instant now = Instant.now();
		Deque<Instant> timestamps = requestTimestamps.computeIfAbsent(key, k -> new ArrayDeque<>());

		synchronized (timestamps) {
			while (!timestamps.isEmpty()
					&& Duration.between(timestamps.peekFirst(), now).compareTo(RATE_LIMIT_WINDOW) > 0) {
				timestamps.pollFirst();
			}
			if (timestamps.size() >= MAX_QUESTIONS_PER_WINDOW) {
				throw new TooManyRequestsException(
						"Too many AI questions. Please wait a few seconds before asking again.");
			}
			timestamps.addLast(now);
		}
	}
}
