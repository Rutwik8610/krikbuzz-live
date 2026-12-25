package com.krikbuzz.backend.service;

import com.krikbuzz.backend.dto.BallResponse;
import com.krikbuzz.backend.dto.CommentaryResponse;
import com.krikbuzz.backend.exception.MatchNotFoundException;
import com.krikbuzz.backend.model.CommentaryEntry;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.repository.CommentaryRepository;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.websocket.MatchUpdatePublisher;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Generates, persists, and broadcasts live AI cricket commentary for recorded deliveries
 * without blocking or modifying match scoring state.
 */
@Service
public class LiveCommentaryService {

	private static final Logger log = LoggerFactory.getLogger(LiveCommentaryService.class);

	private static final String SYSTEM_PROMPT = """
			You are a concise, energetic live cricket commentator.
			Write 1-2 short sentences of natural broadcast commentary for the delivery described.
			Use ONLY the facts provided (batsman, bowler, runs, extras, wicket, score, overs, innings situation).
			Do not invent any other players, statistics, or future outcomes.
			""";

	private final CommentaryRepository commentaryRepository;
	private final MatchRepository matchRepository;
	private final LlmClient llmClient;
	private final MatchUpdatePublisher matchUpdatePublisher;
	private final String commentaryApiKey;

	public LiveCommentaryService(
			CommentaryRepository commentaryRepository,
			MatchRepository matchRepository,
			LlmClient llmClient,
			MatchUpdatePublisher matchUpdatePublisher) {
		this(commentaryRepository, matchRepository, llmClient, matchUpdatePublisher, "");
	}

	@Autowired
	public LiveCommentaryService(
			CommentaryRepository commentaryRepository,
			MatchRepository matchRepository,
			LlmClient llmClient,
			MatchUpdatePublisher matchUpdatePublisher,
			@Value("${app.ai.commentary-api-key:}") String commentaryApiKey) {
		this.commentaryRepository = commentaryRepository;
		this.matchRepository = matchRepository;
		this.llmClient = llmClient;
		this.matchUpdatePublisher = matchUpdatePublisher;
		this.commentaryApiKey = commentaryApiKey == null ? "" : commentaryApiKey.trim();
	}

	public List<CommentaryResponse> getCommentaryForMatch(String matchId) {
		if (!matchRepository.existsById(matchId)) {
			throw new MatchNotFoundException("Match not found with id: " + matchId);
		}
		return commentaryRepository.findByMatchIdOrderBySequenceNumberAsc(matchId)
				.stream()
				.map(CommentaryResponse::from)
				.toList();
	}

	@Async
	public void generateCommentaryAsync(Match match, BallResponse delivery) {
		try {
			generateCommentaryForDelivery(match, delivery);
		} catch (Exception ex) {
			log.warn("Async commentary generation failed for match {} delivery {}",
					match != null ? match.getId() : null,
					delivery != null ? delivery.id() : null,
					ex);
		}
	}

	public CommentaryResponse generateCommentaryForDelivery(Match match, BallResponse delivery) {
		if (match == null || delivery == null || delivery.id() == null) {
			return null;
		}
		if (commentaryRepository.existsByDeliveryId(delivery.id())) {
			return commentaryRepository.findByDeliveryId(delivery.id())
					.map(CommentaryResponse::from)
					.orElse(null);
		}

		String commentaryText;
		boolean aiGenerated;
		try {
			String prompt = buildDeliveryPrompt(match, delivery);
			commentaryText = (!commentaryApiKey.isEmpty() && llmClient instanceof HttpLlmClient httpClient)
					? httpClient.generateAnswerWithKey(SYSTEM_PROMPT, prompt, commentaryApiKey)
					: llmClient.generateAnswer(SYSTEM_PROMPT, prompt);
			aiGenerated = true;
		} catch (Exception ex) {
			log.debug("AI commentary unavailable for delivery {}; using fallback: {}",
					delivery.id(), ex.getMessage());
			commentaryText = buildFallbackCommentary(match, delivery);
			aiGenerated = false;
		}

		CommentaryEntry entry = new CommentaryEntry(
				match.getId(),
				delivery.id(),
				delivery.sequenceNumber(),
				delivery.innings(),
				delivery.overNumber(),
				delivery.ballNumber(),
				commentaryText,
				aiGenerated);

		try {
			CommentaryEntry saved = commentaryRepository.save(entry);
			CommentaryResponse response = CommentaryResponse.from(saved);
			matchUpdatePublisher.publishCommentary(match.getId(), response);
			return response;
		} catch (DuplicateKeyException ex) {
			log.debug("Duplicate commentary prevented for delivery {}", delivery.id());
			return commentaryRepository.findByDeliveryId(delivery.id())
					.map(CommentaryResponse::from)
					.orElse(null);
		}
	}

	static String buildDeliveryPrompt(Match match, BallResponse delivery) {
		boolean battingTeamA = delivery.innings() % 2 == 1;
		String battingTeam = battingTeamA ? match.getTeamA() : match.getTeamB();
		int score = battingTeamA ? match.getTeamAScore() : match.getTeamBScore();
		int wickets = battingTeamA ? match.getTeamAWickets() : match.getTeamBWickets();
		double overs = battingTeamA ? match.getTeamAOvers() : match.getTeamBOvers();

		StringBuilder sb = new StringBuilder();
		sb.append("Match: ").append(match.getTeamA()).append(" vs ").append(match.getTeamB())
				.append(" (").append(match.getMatchType()).append(")\n");
		sb.append("Innings: ").append(delivery.innings()).append(" (").append(battingTeam).append(" batting)\n");
		sb.append("Current Score: ").append(battingTeam).append(" ")
				.append(score).append("/").append(wickets).append(" (").append(overs).append(" overs)\n");
		if (match.getTargetScore() != null) {
			int needed = Math.max(0, match.getTargetScore() - match.getTeamBScore());
			sb.append("Target: ").append(match.getTargetScore())
					.append(" (").append(needed).append(" runs needed)\n");
		}
		sb.append("Delivery: ").append(delivery.overNumber()).append(".").append(delivery.ballNumber()).append("\n");
		sb.append("Bowler: ").append(delivery.bowler()).append("\n");
		sb.append("Batsman: ").append(delivery.batsman()).append("\n");
		sb.append("Runs off bat: ").append(delivery.runsScored()).append("\n");
		sb.append("Extras: ").append(delivery.extras()).append(" (").append(delivery.extraType()).append(")\n");
		sb.append("Wicket: ").append(delivery.isWicket());
		if (delivery.isWicket()) {
			sb.append(" (").append(delivery.wicketType());
			if (delivery.dismissedBatsman() != null) {
				sb.append(", dismissed: ").append(delivery.dismissedBatsman());
			}
			sb.append(")");
		}
		return sb.toString();
	}

	static String buildFallbackCommentary(Match match, BallResponse delivery) {
		boolean battingTeamA = delivery.innings() % 2 == 1;
		String battingTeam = battingTeamA ? match.getTeamA() : match.getTeamB();
		int score = battingTeamA ? match.getTeamAScore() : match.getTeamBScore();
		int wickets = battingTeamA ? match.getTeamAWickets() : match.getTeamBWickets();

		String outcome;
		if (delivery.isWicket()) {
			String outBatter = delivery.dismissedBatsman() != null
					? delivery.dismissedBatsman()
					: delivery.batsman();
			outcome = "WICKET! " + outBatter + " is out ("
					+ (delivery.wicketType() != null ? delivery.wicketType() : "OUT") + ")";
		} else if (delivery.extraType() != ExtraType.NONE) {
			outcome = delivery.extraType() + " (" + delivery.extras() + " extra"
					+ (delivery.extras() == 1 ? "" : "s")
					+ (delivery.runsScored() > 0 ? ", " + delivery.runsScored() + " off bat" : "")
					+ ")";
		} else if (delivery.runsScored() == 6) {
			outcome = "SIX! Massive hit over the boundary";
		} else if (delivery.runsScored() == 4) {
			outcome = "FOUR! Timed cleanly to the fence";
		} else if (delivery.runsScored() == 0) {
			outcome = "Dot ball, no run";
		} else {
			outcome = delivery.runsScored() + (delivery.runsScored() == 1 ? " run" : " runs");
		}

		return String.format("%d.%d: %s to %s, %s. (%s %d/%d)",
				delivery.overNumber(),
				delivery.ballNumber(),
				delivery.bowler(),
				delivery.batsman(),
				outcome,
				battingTeam,
				score,
				wickets);
	}
}
