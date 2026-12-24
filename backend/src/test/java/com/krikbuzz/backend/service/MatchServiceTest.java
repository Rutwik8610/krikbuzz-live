package com.krikbuzz.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.krikbuzz.backend.dto.CreateMatchRequest;
import com.krikbuzz.backend.dto.MatchResponse;
import com.krikbuzz.backend.dto.UpdateMatchRequest;
import com.krikbuzz.backend.exception.InvalidMatchConfigurationException;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.exception.ResourceConflictException;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.TossDecision;
import com.krikbuzz.backend.repository.MatchRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

/**
 * Unit tests for {@link MatchService}.
 */
@ExtendWith(MockitoExtension.class)
class MatchServiceTest {

	@Mock
	private MatchRepository matchRepository;

	@Mock
	private PredictionService predictionService;

	@InjectMocks
	private MatchService matchService;

	@Test
	void createMatchSavesAndReturnsMatchResponse() {
		CreateMatchRequest request = new CreateMatchRequest(
				"India", "Australia", "Wankhede Stadium", MatchType.ODI, "India", TossDecision.BAT);

		when(matchRepository.save(any(Match.class))).thenAnswer(invocation -> {
			Match match = invocation.getArgument(0);
			match.setId("match-1");
			return match;
		});

		MatchResponse response = matchService.createMatch(request);

		assertEquals("match-1", response.id());
		assertEquals("India", response.teamA());
		assertEquals("Australia", response.teamB());
		assertEquals("Wankhede Stadium", response.venue());
		assertEquals(MatchType.ODI, response.matchType());
		assertEquals(MatchStatus.UPCOMING, response.status());
		assertEquals("India", response.tossWinner());
		assertEquals(TossDecision.BAT, response.tossDecision());
		assertNotNull(response.createdAt());
	}

	@Test
	void createMatchRejectsSameTeamPlayingAgainstItself() {
		CreateMatchRequest request = new CreateMatchRequest(
				"India", " india ", "MCG", MatchType.T20, null, null);

		assertThrows(InvalidMatchConfigurationException.class, () -> matchService.createMatch(request));
		verify(matchRepository, never()).save(any());
	}

	@Test
	void createMatchRejectsInvalidTossWinner() {
		CreateMatchRequest request = new CreateMatchRequest(
				"India", "England", "Lord's", MatchType.TEST, "Australia", TossDecision.BAT);

		assertThrows(InvalidMatchConfigurationException.class, () -> matchService.createMatch(request));
		verify(matchRepository, never()).save(any());
	}

	@Test
	void getAllMatchesReturnsMappedDtos() {
		Match match = new Match("India", "Pakistan", "MCG", MatchType.T20);
		match.setId("match-2");
		when(matchRepository.findAll(any(Sort.class))).thenReturn(List.of(match));

		List<MatchResponse> matches = matchService.getAllMatches();

		assertEquals(1, matches.size());
		assertEquals("match-2", matches.getFirst().id());
	}

	@Test
	void getMatchByIdReturnsDtoWhenFoundAndThrowsWhenMissing() {
		Match match = new Match("Australia", "New Zealand", "SCG", MatchType.ODI);
		match.setId("match-3");
		when(matchRepository.findById("match-3")).thenReturn(Optional.of(match));
		when(matchRepository.findById("missing")).thenReturn(Optional.empty());

		MatchResponse found = matchService.getMatchById("match-3");
		assertEquals("match-3", found.id());

		assertThrows(MatchNotFoundException.class, () -> matchService.getMatchById("missing"));
	}

	@Test
	void getMatchesByStatusReturnsFilteredDtos() {
		Match liveMatch = new Match("India", "South Africa", "Eden Gardens", MatchType.T20);
		liveMatch.setId("match-4");
		liveMatch.setStatus(MatchStatus.LIVE);
		when(matchRepository.findByStatusOrderByCreatedAtDesc(MatchStatus.LIVE)).thenReturn(List.of(liveMatch));

		List<MatchResponse> matches = matchService.getMatchesByStatus(MatchStatus.LIVE);

		assertEquals(1, matches.size());
		assertEquals(MatchStatus.LIVE, matches.getFirst().status());
	}

	@Test
	void updateStartAndCancelEnforceUpcomingStatus() {
		Match upcoming = new Match("India", "Australia", "MCG", MatchType.T20);
		upcoming.setId("m-up");
		when(matchRepository.findById("m-up")).thenReturn(Optional.of(upcoming));
		when(matchRepository.save(any(Match.class))).thenAnswer(inv -> inv.getArgument(0));

		MatchResponse updated = matchService.updateUpcomingMatch("m-up",
				new UpdateMatchRequest("India", "England", "Lord's", MatchType.ODI, "India", TossDecision.BAT));
		assertEquals("England", updated.teamB());
		assertEquals("Lord's", updated.venue());

		MatchResponse started = matchService.startMatch("m-up");
		assertEquals(MatchStatus.LIVE, started.status());

		assertThrows(ResourceConflictException.class, () -> matchService.cancelMatch("m-up"));
		assertThrows(ResourceConflictException.class, () -> matchService.updateUpcomingMatch("m-up",
				new UpdateMatchRequest("India", "England", "Lord's", MatchType.ODI, null, null)));
	}
}
