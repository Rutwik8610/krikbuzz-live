package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.CommentaryResponse;
import com.krikbuzz.backend.exception.AiProviderException;
import com.krikbuzz.backend.model.CommentaryEntry;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.repository.CommentaryRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.websocket.MatchUpdatePublisher;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for {@link LiveCommentaryService}.
 */
@ExtendWith(MockitoExtension.class)
class LiveCommentaryServiceTest {

	@Mock
	private CommentaryRepository commentaryRepository;

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private LlmClient llmClient;

	@Mock
	private MatchUpdatePublisher matchUpdatePublisher;

	@InjectMocks
	private LiveCommentaryService liveCommentaryService;

	@Test
	void generatesPersistsAndPublishesAiCommentaryForDelivery() {
		Match match = new Match("India", "Australia", "Wankhede", MatchType.T20);
		match.setId("m-1");
		match.setStatus(MatchStatus.LIVE);
		match.setTeamAScore(10);

		BallResponse delivery = new BallResponse(
				"b-1", "m-1", 1, 0, 1, 1L, "Rohit", "Gill", "Starc", 4, 0,
				ExtraType.NONE, false, null, null, null, Instant.now());

		when(commentaryRepository.existsByDeliveryId("b-1")).thenReturn(false);
		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenReturn("Cracking cover drive by Rohit off Starc for four!");
		when(commentaryRepository.save(any(CommentaryEntry.class))).thenAnswer(inv -> {
			CommentaryEntry entry = inv.getArgument(0);
			entry.setId("comm-1");
			return entry;
		});

		CommentaryResponse response = liveCommentaryService.generateCommentaryForDelivery(match, delivery);

		assertTrue(response.aiGenerated());
		assertEquals("Cracking cover drive by Rohit off Starc for four!", response.commentaryText());
		verify(matchUpdatePublisher).publishCommentary(eq("m-1"), any(CommentaryResponse.class));
	}

	@Test
	void usesFallbackCommentaryWhenAiProviderFails() {
		Match match = new Match("India", "Australia", "Wankhede", MatchType.T20);
		match.setId("m-2");
		match.setStatus(MatchStatus.LIVE);
		match.setTeamAScore(6);

		BallResponse delivery = new BallResponse(
				"b-2", "m-2", 1, 0, 2, 2L, "Rohit", "Gill", "Starc", 6, 0,
				ExtraType.NONE, false, null, null, null, Instant.now());

		when(commentaryRepository.existsByDeliveryId("b-2")).thenReturn(false);
		when(llmClient.generateAnswer(anyString(), anyString()))
				.thenThrow(new AiProviderException("AI provider unavailable"));
		when(commentaryRepository.save(any(CommentaryEntry.class))).thenAnswer(inv -> {
			CommentaryEntry entry = inv.getArgument(0);
			entry.setId("comm-2");
			return entry;
		});

		CommentaryResponse response = liveCommentaryService.generateCommentaryForDelivery(match, delivery);

		assertFalse(response.aiGenerated());
		assertTrue(response.commentaryText().contains("SIX!"));
		verify(matchUpdatePublisher).publishCommentary(eq("m-2"), any(CommentaryResponse.class));
	}

	@Test
	void preventsDuplicateCommentaryForSameDelivery() {
		Match match = new Match("India", "Australia", "Wankhede", MatchType.T20);
		match.setId("m-3");
		BallResponse delivery = new BallResponse(
				"b-dup", "m-3", 1, 0, 1, 1L, "Rohit", "Gill", "Starc", 1, 0,
				ExtraType.NONE, false, null, null, null, Instant.now());

		CommentaryEntry existing = new CommentaryEntry("m-3", "b-dup", 1L, 1, 0, 1, "Existing", true);
		existing.setId("comm-dup");

		when(commentaryRepository.existsByDeliveryId("b-dup")).thenReturn(true);
		when(commentaryRepository.findByDeliveryId("b-dup")).thenReturn(Optional.of(existing));

		CommentaryResponse response = liveCommentaryService.generateCommentaryForDelivery(match, delivery);

		assertEquals("comm-dup", response.id());
		verify(llmClient, never()).generateAnswer(anyString(), anyString());
		verify(commentaryRepository, never()).save(any());
	}
}
