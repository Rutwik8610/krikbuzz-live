package com.krikbuzz.backend.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Integration tests for {@link MatchRepository} status queries against MongoDB.
 */
@SpringBootTest
class MatchRepositoryTest {

	@Autowired
	private MatchRepository matchRepository;

	private final List<String> createdMatchIds = new ArrayList<>();

	@AfterEach
	void cleanUp() {
		if (!createdMatchIds.isEmpty()) {
			matchRepository.deleteAllById(createdMatchIds);
			createdMatchIds.clear();
		}
	}

	@Test
	void findByStatusReturnsOnlyMatchesWithRequestedStatus() {
		Match upcoming = new Match("India", "England", "Lord's", MatchType.TEST);
		upcoming.setStatus(MatchStatus.UPCOMING);

		Match liveOlder = new Match("India", "Pakistan", "MCG", MatchType.T20);
		liveOlder.setStatus(MatchStatus.LIVE);
		liveOlder.setCreatedAt(Instant.now().minusSeconds(60));

		Match liveNewer = new Match("Australia", "South Africa", "SCG", MatchType.ODI);
		liveNewer.setStatus(MatchStatus.LIVE);
		liveNewer.setCreatedAt(Instant.now());

		Match savedUpcoming = matchRepository.save(upcoming);
		Match savedLiveOlder = matchRepository.save(liveOlder);
		Match savedLiveNewer = matchRepository.save(liveNewer);
		createdMatchIds.add(savedUpcoming.getId());
		createdMatchIds.add(savedLiveOlder.getId());
		createdMatchIds.add(savedLiveNewer.getId());

		List<Match> liveMatches = matchRepository.findByStatus(MatchStatus.LIVE);
		List<String> liveIds = liveMatches.stream().map(Match::getId).toList();
		assertTrue(liveIds.contains(savedLiveOlder.getId()));
		assertTrue(liveIds.contains(savedLiveNewer.getId()));
		assertTrue(liveMatches.stream().allMatch(match -> match.getStatus() == MatchStatus.LIVE));

		List<Match> orderedLive = matchRepository.findByStatusOrderByCreatedAtDesc(MatchStatus.LIVE);
		int newerIndex = orderedLive.stream().map(Match::getId).toList().indexOf(savedLiveNewer.getId());
		int olderIndex = orderedLive.stream().map(Match::getId).toList().indexOf(savedLiveOlder.getId());
		assertTrue(newerIndex >= 0 && olderIndex > newerIndex);
		assertEquals(MatchStatus.UPCOMING, matchRepository.findById(savedUpcoming.getId()).orElseThrow().getStatus());
	}
}
