package com.krikbuzz.backend.controller;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.exception.AiProviderException;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.service.LlmClient;
import com.krikbuzz.backend.service.ScoringService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Integration tests for {@code POST /api/matches/{matchId}/ask}.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MatchAiControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private BallRepository ballRepository;

	@Autowired
	private ScoringService scoringService;

	@MockitoBean
	private LlmClient llmClient;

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
	void askMatchRetrievesRealDatabaseRecordsAndHandlesProviderAndValidationErrors() throws Exception {
		Match match = matchRepository.save(new Match("India", "Australia", "Wankhede", MatchType.T20));
		createdMatchId = match.getId();

		scoringService.recordDelivery(createdMatchId, new RecordDeliveryRequest(
				"Rohit Sharma", "Shubman Gill", "Mitchell Starc", 6, 0,
				ExtraType.NONE, false, null, null, "Massive six over mid-wicket!"));

		when(llmClient.getProviderName()).thenReturn("gemini");
		when(llmClient.getModelName()).thenReturn("gemini-2.5-flash");
		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenReturn("Shubman Gill is on strike with Rohit Sharma at the non-striker end.");

		mockMvc.perform(post("/api/matches/{matchId}/ask", createdMatchId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"question\": \"Who is currently batting?\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.matchId").value(createdMatchId))
				.andExpect(jsonPath("$.answer").value("Shubman Gill is on strike with Rohit Sharma at the non-striker end."))
				.andExpect(jsonPath("$.provider").value("gemini"));

		ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
		verify(llmClient, atLeastOnce()).generateAnswer(anyString(), promptCaptor.capture());
		assertTrue(promptCaptor.getAllValues().stream()
				.anyMatch(p -> p.contains("Rohit Sharma") && p.contains("Massive six over mid-wicket!")));

		// Validation error -> 400
		mockMvc.perform(post("/api/matches/{matchId}/ask", createdMatchId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"question\": \"hi\"}"))
				.andExpect(status().isBadRequest());

		// Unknown match -> 404
		mockMvc.perform(post("/api/matches/non-existent-match/ask")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"question\": \"Who is batting?\"}"))
				.andExpect(status().isNotFound());

		// Provider unavailable -> 503
		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenThrow(new AiProviderException("AI provider unavailable"));
		mockMvc.perform(post("/api/matches/{matchId}/ask", createdMatchId)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"question\": \"What is the run rate?\"}"))
				.andExpect(status().isServiceUnavailable());
	}
}
