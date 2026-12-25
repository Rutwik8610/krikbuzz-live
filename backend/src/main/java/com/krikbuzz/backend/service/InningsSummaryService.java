package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.InningsSummaryResponse;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.InningsSummary;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.repository.BallRepository;
import com.krikbuzz.backend.repository.InningsSummaryRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.websocket.MatchUpdatePublisher;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Generates, persists, and broadcasts an AI innings summary with 3 key highlights when an innings ends.
 */
@Service
public class InningsSummaryService {

	private static final Logger log = LoggerFactory.getLogger(InningsSummaryService.class);

	private static final String SYSTEM_PROMPT = """
			You are a cricket analyst summarizing a completed innings.
			Using ONLY the facts provided, respond in this exact format:
			SUMMARY: <1-2 concise sentences summarizing the innings>
			HIGHLIGHT_1: <key highlight 1>
			HIGHLIGHT_2: <key highlight 2>
			HIGHLIGHT_3: <key highlight 3>
			Do not invent any players, scores, or events not present in the data.
			""";

	private final InningsSummaryRepository summaryRepository;
	private final MatchRepository matchRepository;
	private final BallRepository ballRepository;
	private final LlmClient llmClient;
	private final MatchUpdatePublisher matchUpdatePublisher;
	private final String commentaryApiKey;

	public InningsSummaryService(
			InningsSummaryRepository summaryRepository,
			MatchRepository matchRepository,
			BallRepository ballRepository,
			LlmClient llmClient,
			MatchUpdatePublisher matchUpdatePublisher) {
		this(summaryRepository, matchRepository, ballRepository, llmClient, matchUpdatePublisher, "");
	}

	@Autowired
	public InningsSummaryService(
			InningsSummaryRepository summaryRepository,
			MatchRepository matchRepository,
			BallRepository ballRepository,
			LlmClient llmClient,
			MatchUpdatePublisher matchUpdatePublisher,
			@Value("${app.ai.commentary-api-key:}") String commentaryApiKey) {
		this.summaryRepository = summaryRepository;
		this.matchRepository = matchRepository;
		this.ballRepository = ballRepository;
		this.llmClient = llmClient;
		this.matchUpdatePublisher = matchUpdatePublisher;
		this.commentaryApiKey = commentaryApiKey == null ? "" : commentaryApiKey.trim();
	}

	public List<InningsSummaryResponse> getSummariesForMatch(String matchId) {
		if (!matchRepository.existsById(matchId)) {
			throw new MatchNotFoundException("Match not found with id: " + matchId);
		}
		return summaryRepository.findByMatchIdOrderByInningsAsc(matchId)
				.stream()
				.map(InningsSummaryResponse::from)
				.toList();
	}

	@Async
	public void generateSummaryAsync(Match match, int completedInnings) {
		try {
			generateSummaryForInnings(match, completedInnings);
		} catch (Exception ex) {
			log.warn("Async innings summary generation failed for match {} innings {}",
					match != null ? match.getId() : null, completedInnings, ex);
		}
	}

	public InningsSummaryResponse generateSummaryForInnings(Match match, int completedInnings) {
		if (match == null || match.getId() == null || completedInnings < 1) {
			return null;
		}
		if (summaryRepository.existsByMatchIdAndInnings(match.getId(), completedInnings)) {
			return summaryRepository.findByMatchIdAndInnings(match.getId(), completedInnings)
					.map(InningsSummaryResponse::from)
					.orElse(null);
		}

		List<Ball> balls = ballRepository.findByMatchIdAndInningsOrderBySequenceNumberAsc(
				match.getId(), completedInnings);
		InningsStats stats = computeInningsStats(match, completedInnings, balls);

		String summaryText;
		List<String> highlights;
		boolean aiGenerated;

		try {
			String prompt = buildPrompt(match, completedInnings, stats);
			String raw = (!commentaryApiKey.isEmpty() && llmClient instanceof HttpLlmClient httpClient)
					? httpClient.generateAnswerWithKey(SYSTEM_PROMPT, prompt, commentaryApiKey)
					: llmClient.generateAnswer(SYSTEM_PROMPT, prompt);
			ParsedAiSummary parsed = parseAiResponse(raw, stats);
			summaryText = parsed.summaryText();
			highlights = parsed.highlights();
			aiGenerated = true;
		} catch (Exception ex) {
			log.debug("AI innings summary unavailable for match {} innings {}; using fallback: {}",
					match.getId(), completedInnings, ex.getMessage());
			summaryText = buildFallbackSummary(stats);
			highlights = buildFallbackHighlights(stats);
			aiGenerated = false;
		}

		InningsSummary entry = new InningsSummary(
				match.getId(),
				completedInnings,
				stats.battingTeam(),
				summaryText,
				highlights,
				aiGenerated);

		InningsSummary saved;
		try {
			saved = summaryRepository.save(entry);
		} catch (DuplicateKeyException ex) {
			return summaryRepository.findByMatchIdAndInnings(match.getId(), completedInnings)
					.map(InningsSummaryResponse::from)
					.orElse(null);
		}

		InningsSummaryResponse response = InningsSummaryResponse.from(saved);
		matchUpdatePublisher.publishInningsSummary(match.getId(), response);
		return response;
	}

	private static InningsStats computeInningsStats(Match match, int innings, List<Ball> balls) {
		boolean teamABatting = innings % 2 == 1;
		String battingTeam = teamABatting ? match.getTeamA() : match.getTeamB();
		String bowlingTeam = teamABatting ? match.getTeamB() : match.getTeamA();

		int totalRuns = balls.stream().mapToInt(b -> b.getRunsScored() + b.getExtras()).sum();
		int totalWickets = (int) balls.stream().filter(Ball::isWicket).count();
		int fours = (int) balls.stream().filter(b -> b.getRunsScored() == 4).count();
		int sixes = (int) balls.stream().filter(b -> b.getRunsScored() == 6).count();
		int extras = balls.stream().mapToInt(Ball::getExtras).sum();

		Map<String, Integer> batterRuns = new LinkedHashMap<>();
		Map<String, Integer> batterBalls = new LinkedHashMap<>();
		Map<String, Integer> bowlerWickets = new LinkedHashMap<>();
		Map<String, Integer> bowlerRuns = new LinkedHashMap<>();

		for (Ball b : balls) {
			if (b.getBatsman() != null) {
				batterRuns.merge(b.getBatsman(), b.getRunsScored(), Integer::sum);
				if (b.getExtraType() != com.krikbuzz.backend.model.ExtraType.WIDE) {
					batterBalls.merge(b.getBatsman(), 1, Integer::sum);
				}
			}
			if (b.getBowler() != null) {
				bowlerRuns.merge(b.getBowler(), b.getRunsScored() + b.getExtras(), Integer::sum);
				if (b.isWicket() && !"RUN_OUT".equalsIgnoreCase(b.getWicketType())) {
					bowlerWickets.merge(b.getBowler(), 1, Integer::sum);
				}
			}
		}

		String topBatter = batterRuns.entrySet().stream()
				.max(Map.Entry.comparingByValue())
				.map(e -> e.getKey() + " (" + e.getValue() + " off "
						+ batterBalls.getOrDefault(e.getKey(), 0) + " balls)")
				.orElse("No batters recorded");

		String topBowler = bowlerWickets.entrySet().stream()
				.max(Map.Entry.comparingByValue())
				.map(e -> e.getKey() + " (" + e.getValue() + "/"
						+ bowlerRuns.getOrDefault(e.getKey(), 0) + ")")
				.orElse("No bowler wickets recorded");

		double overs = teamABatting ? match.getTeamAOvers() : match.getTeamBOvers();
		return new InningsStats(
				battingTeam, bowlingTeam, totalRuns, totalWickets, overs,
				fours, sixes, extras, topBatter, topBowler);
	}

	private static String buildPrompt(Match match, int innings, InningsStats stats) {
		return String.format(
				"Match: %s vs %s (%s at %s). Innings %d ended. Batting team: %s scored %d/%d in %.1f overs. "
						+ "Boundaries: %d fours, %d sixes. Extras: %d. Top batter: %s. Top bowler: %s.",
				match.getTeamA(),
				match.getTeamB(),
				match.getMatchType(),
				match.getVenue(),
				innings,
				stats.battingTeam(),
				stats.totalRuns(),
				stats.totalWickets(),
				stats.overs(),
				stats.fours(),
				stats.sixes(),
				stats.extras(),
				stats.topBatter(),
				stats.topBowler());
	}

	private static ParsedAiSummary parseAiResponse(String raw, InningsStats stats) {
		String summaryText = null;
		List<String> highlights = new ArrayList<>();
		if (raw != null) {
			for (String line : raw.split("\\R")) {
				String trimmed = line.trim();
				if (trimmed.toUpperCase().startsWith("SUMMARY:")) {
					summaryText = trimmed.substring("SUMMARY:".length()).trim();
				} else if (trimmed.toUpperCase().matches("^HIGHLIGHT_\\d+:.*")) {
					String val = trimmed.replaceFirst("(?i)^HIGHLIGHT_\\d+:\\s*", "").trim();
					if (!val.isEmpty()) {
						highlights.add(val);
					}
				}
			}
		}
		if (summaryText == null || summaryText.isBlank()) {
			summaryText = buildFallbackSummary(stats);
		}
		List<String> fallbackHighlights = buildFallbackHighlights(stats);
		while (highlights.size() < 3) {
			highlights.add(fallbackHighlights.get(highlights.size()));
		}
		return new ParsedAiSummary(summaryText, highlights.subList(0, 3));
	}

	private static String buildFallbackSummary(InningsStats stats) {
		return String.format("%s finished their innings at %d/%d (%.1f overs) against %s.",
				stats.battingTeam(), stats.totalRuns(), stats.totalWickets(),
				stats.overs(), stats.bowlingTeam());
	}

	private static List<String> buildFallbackHighlights(InningsStats stats) {
		return List.of(
				"Top batting performance: " + stats.topBatter(),
				"Top bowling performance: " + stats.topBowler(),
				String.format("Boundary count: %d fours and %d sixes (%d extras)",
						stats.fours(), stats.sixes(), stats.extras()));
	}

	private record InningsStats(
			String battingTeam,
			String bowlingTeam,
			int totalRuns,
			int totalWickets,
			double overs,
			int fours,
			int sixes,
			int extras,
			String topBatter,
			String topBowler) {
	}

	private record ParsedAiSummary(String summaryText, List<String> highlights) {
	}
}
