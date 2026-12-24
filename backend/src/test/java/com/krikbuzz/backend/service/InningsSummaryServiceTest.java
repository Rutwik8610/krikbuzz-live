package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.InningsSummaryResponse;
import com.krikbuzz.backend.exception.AiProviderException;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.InningsSummary;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.InningsSummaryRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.websocket.MatchUpdatePublisher;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link InningsSummaryService}.
 */
@ExtendWith(MockitoExtension.class)
class InningsSummaryServiceTest {

	@Mock
	private InningsSummaryRepository summaryRepository;

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private BallRepository ballRepository;

	@Mock
	private LlmClient llmClient;

	@Mock
	private MatchUpdatePublisher matchUpdatePublisher;

	@InjectMocks
	private InningsSummaryService inningsSummaryService;

	@Test
	void generatesAiSummaryWithThreeHighlightsAndBroadcasts() {
		Match match = new Match("India", "Australia", "MCG", MatchType.T20);
		match.setId("m-1");
		match.setTeamAScore(180);
		match.setTeamAWickets(5);
		match.setTeamAOvers(20.0);

		Ball b1 = new Ball("m-1", 1, 0, 1, 1L, "Virat Kohli", "Mitchell Starc");
		b1.setRunsScored(6);

		when(summaryRepository.existsByMatchIdAndInnings("m-1", 1)).thenReturn(false);
		when(ballRepository.findByMatchIdAndInningsOrderBySequenceNumberAsc("m-1", 1))
				.thenReturn(List.of(b1));
		when(llmClient.generateAnswer(anyString(), anyString())).thenReturn("""
				SUMMARY: India posted a strong 180/5 in 20 overs led by Virat Kohli.
				HIGHLIGHT_1: Virat Kohli hammered a massive six early on.
				HIGHLIGHT_2: India maintained momentum through the middle overs.
				HIGHLIGHT_3: Australia picked up 5 wickets but conceded 180.
				""");
		when(summaryRepository.save(any(InningsSummary.class))).thenAnswer(inv -> {
			InningsSummary s = inv.getArgument(0);
			s.setId("sum-1");
			return s;
		});

		InningsSummaryResponse res = inningsSummaryService.generateSummaryForInnings(match, 1);

		assertNotNull(res);
		assertTrue(res.aiGenerated());
		assertEquals(3, res.highlights().size());
		assertTrue(res.summaryText().contains("India posted"));
		verify(matchUpdatePublisher).publishInningsSummary(eq("m-1"), eq(res));
	}

	@Test
	void fallsBackToThreeDeterministicHighlightsWhenAiUnavailable() {
		Match match = new Match("India", "Australia", "MCG", MatchType.T20);
		match.setId("m-1");
		match.setTeamAOvers(20.0);

		when(summaryRepository.existsByMatchIdAndInnings("m-1", 1)).thenReturn(false);
		when(ballRepository.findByMatchIdAndInningsOrderBySequenceNumberAsc("m-1", 1))
				.thenReturn(List.of());
		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenThrow(new AiProviderException("Unavailable"));
		when(summaryRepository.save(any(InningsSummary.class))).thenAnswer(inv -> {
			InningsSummary s = inv.getArgument(0);
			s.setId("sum-2");
			return s;
		});

		InningsSummaryResponse res = inningsSummaryService.generateSummaryForInnings(match, 1);

		assertNotNull(res);
		assertFalse(res.aiGenerated());
		assertEquals(3, res.highlights().size());
	}

	@Test
	void skipsDuplicateSummaryForSameInnings() {
		Match match = new Match("India", "Australia", "MCG", MatchType.T20);
		match.setId("m-1");
		InningsSummary existing = new InningsSummary(
				"m-1", 1, "India", "Summary", List.of("H1", "H2", "H3"), true);
		existing.setId("sum-1");

		when(summaryRepository.existsByMatchIdAndInnings("m-1", 1)).thenReturn(true);
		when(summaryRepository.findByMatchIdAndInnings("m-1", 1)).thenReturn(Optional.of(existing));

		InningsSummaryResponse res = inningsSummaryService.generateSummaryForInnings(match, 1);

		assertNotNull(res);
		verify(summaryRepository, never()).save(any());
	}
}
