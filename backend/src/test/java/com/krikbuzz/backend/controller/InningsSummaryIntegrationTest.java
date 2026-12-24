package com.krikbuzz.backend.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.krikbuzz.backend.dto.RecordDeliveryRequest;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.InningsSummaryRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.service.LlmClient;
import com.krikbuzz.backend.service.ScoringService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Integration test verifying AI innings summary with 3 highlights is created when an innings ends.
 */
@SpringBootTest
@AutoConfigureMockMvc
class InningsSummaryIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MatchRepository matchRepository;

	@Autowired
	private BallRepository ballRepository;

	@Autowired
	private InningsSummaryRepository summaryRepository;

	@Autowired
	private ScoringService scoringService;

	@MockitoBean
	private LlmClient llmClient;

	private String createdMatchId;

	@AfterEach
	void cleanUp() {
		if (createdMatchId != null) {
			summaryRepository.deleteAll(
					summaryRepository.findByMatchIdOrderByInningsAsc(createdMatchId));
			ballRepository.deleteAll(
					ballRepository.findByMatchIdOrderBySequenceNumberAsc(createdMatchId));
			matchRepository.deleteById(createdMatchId);
			createdMatchId = null;
		}
	}

	@Test
	void generatesThreeHighlightSummaryWhenInningsEnds() throws Exception {
		Match match = new Match("India", "Australia", "Wankhede", MatchType.T20);
		match.setStatus(MatchStatus.LIVE);
		match.setTeamAWickets(9);
		Match saved = matchRepository.save(match);
		createdMatchId = saved.getId();

		when(llmClient.generateAnswer(anyString(), anyString())).thenReturn("""
				SUMMARY: India finished their first innings after losing their final wicket.
				HIGHLIGHT_1: Starc struck with the decisive 10th wicket.
				HIGHLIGHT_2: India reached the end of innings 1.
				HIGHLIGHT_3: Australia will chase the target in innings 2.
				""");

		// 10th wicket ends innings 1 -> triggers async InningsSummaryService
		scoringService.recordDelivery(createdMatchId, new RecordDeliveryRequest(
				"Mohammed Siraj", "Jasprit Bumrah", "Mitchell Starc", 0, 0,
				ExtraType.NONE, true, "BOWLED", "Mohammed Siraj", "Cleaned him up!"));

		// Wait briefly for @Async summary generation to persist
		long deadline = System.currentTimeMillis() + 3000;
		while (System.currentTimeMillis() < deadline
				&& summaryRepository.findByMatchIdAndInnings(createdMatchId, 1).isEmpty()) {
			Thread.sleep(50);
		}

		mockMvc.perform(get("/api/matches/{id}/summaries", createdMatchId))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(1)))
				.andExpect(jsonPath("$[0].innings").value(1))
				.andExpect(jsonPath("$[0].battingTeam").value("India"))
				.andExpect(jsonPath("$[0].highlights", hasSize(3)));
	}
}
