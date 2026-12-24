package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.AskMatchRequest;
import com.krikbuzz.backend.dto.AskMatchResponse;
import com.krikbuzz.backend.exception.AiProviderException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.exception.TooManyRequestsException;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

/**
 * Unit tests for {@link MatchAiService} and {@link MatchContextBuilder}.
 */
@ExtendWith(MockitoExtension.class)
class MatchAiServiceTest {

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private BallRepository ballRepository;

	@Mock
	private LlmClient llmClient;

	private MatchAiService matchAiService;

	@BeforeEach
	void setUp() {
		MatchContextBuilder contextBuilder = new MatchContextBuilder(new ObjectMapper());
		matchAiService = new MatchAiService(matchRepository, ballRepository, contextBuilder, llmClient);
	}

	@Test
	void askMatchPassesGroundedDatabaseContextToLlmClient() {
		Match match = new Match("India", "Australia", "Wankhede", MatchType.T20);
		match.setId("m-ai-1");
		match.setStatus(MatchStatus.LIVE);
		match.setCurrentInnings(2);
		match.setTeamAScore(160);
		match.setTeamAWickets(6);
		match.setTeamAOvers(20.0);
		match.setTargetScore(161);
		match.setTeamBScore(120);
		match.setTeamBWickets(3);
		match.setTeamBOvers(15.0);
		match.setCurrentStriker("Glenn Maxwell");
		match.setCurrentNonStriker("Marcus Stoinis");
		match.setCurrentBowler("Jasprit Bumrah");

		Ball ball = new Ball("m-ai-1", 2, 14, 6, 90L, "Glenn Maxwell", "Jasprit Bumrah");
		ball.setRunsScored(4);
		ball.setCommentary("Driven past point for four!");

		when(matchRepository.findById("m-ai-1")).thenReturn(Optional.of(match));
		when(ballRepository.findByMatchIdOrderBySequenceNumberAsc("m-ai-1")).thenReturn(List.of(ball));
		when(llmClient.getProviderName()).thenReturn("gemini");
		when(llmClient.getModelName()).thenReturn("gemini-2.5-flash");
		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenReturn("Australia need 41 runs to win.");

		AskMatchResponse response = matchAiService.askMatch(
				"m-ai-1", "user-1", new AskMatchRequest("How many runs are required to win?"));

		assertEquals("Australia need 41 runs to win.", response.answer());
		assertEquals("gemini", response.provider());

		ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
		verify(llmClient).generateAnswer(anyString(), promptCaptor.capture());
		String prompt = promptCaptor.getValue();
		assertTrue(prompt.contains("\"runsRequiredToWin\":41"));
		assertTrue(prompt.contains("\"currentStriker\":\"Glenn Maxwell\""));
		assertTrue(prompt.contains("\"currentBowler\":\"Jasprit Bumrah\""));
		assertTrue(prompt.contains("Driven past point for four!"));
	}

	@Test
	void askMatchThrowsNotFoundForMissingMatchAndPropagatesProviderFailures() {
		when(matchRepository.findById("missing")).thenReturn(Optional.empty());
		assertThrows(MatchNotFoundException.class, () -> matchAiService.askMatch(
				"missing", "user-2", new AskMatchRequest("Who is batting?")));

		Match match = new Match("India", "England", "Lord's", MatchType.ODI);
		match.setId("m-ai-err");
		when(matchRepository.findById("m-ai-err")).thenReturn(Optional.of(match));
		when(ballRepository.findByMatchIdOrderBySequenceNumberAsc("m-ai-err")).thenReturn(List.of());
		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenThrow(new AiProviderException("AI provider is not configured"));

		assertThrows(AiProviderException.class, () -> matchAiService.askMatch(
				"m-ai-err", "user-3", new AskMatchRequest("Who is batting?")));
	}

	@Test
	void askMatchEnforcesRateLimitPerCaller() {
		Match match = new Match("India", "Pakistan", "MCG", MatchType.T20);
		match.setId("m-ai-rl");
		when(matchRepository.findById("m-ai-rl")).thenReturn(Optional.of(match));
		when(ballRepository.findByMatchIdOrderBySequenceNumberAsc("m-ai-rl")).thenReturn(List.of());
		when(llmClient.generateAnswer(anyString(), anyString())).thenReturn("Answer");
		when(llmClient.getProviderName()).thenReturn("gemini");
		when(llmClient.getModelName()).thenReturn("gemini-2.5-flash");

		for (int i = 0; i < 5; i++) {
			matchAiService.askMatch("m-ai-rl", "rl-user", new AskMatchRequest("Question " + i));
		}

		assertThrows(TooManyRequestsException.class, () -> matchAiService.askMatch(
				"m-ai-rl", "rl-user", new AskMatchRequest("Sixth question")));
	}

	@Test
	void httpLlmClientThrowsWhenApiKeyIsMissing() {
		HttpLlmClient client = new HttpLlmClient(
				new ObjectMapper(), "gemini", "", "gemini-2.5-flash",
				"https://generativelanguage.googleapis.com/v1beta", 5000);
		assertThrows(AiProviderException.class, () -> client.generateAnswer("sys", "user"));
	}
}
