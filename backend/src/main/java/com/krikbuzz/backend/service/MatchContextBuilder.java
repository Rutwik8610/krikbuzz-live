package com.krikbuzz.backend.service;

import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.ExtraType;
import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Builds a strictly grounded JSON match context from {@link Match} and {@link Ball} records
 * so the LLM can answer questions without inventing scores or player statistics.
 */
@Component
public class MatchContextBuilder {

	private static final int RECENT_DELIVERIES_LIMIT = 12;
	private final ObjectMapper objectMapper;

	public MatchContextBuilder(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public String buildContextJson(Match match, List<Ball> deliveries) {
		Map<String, Object> root = new LinkedHashMap<>();
		root.put("matchId", match.getId());
		root.put("teams", match.getTeamA() + " vs " + match.getTeamB());
		root.put("venue", match.getVenue());
		root.put("matchType", match.getMatchType());
		root.put("status", match.getStatus());
		root.put("currentInnings", match.getCurrentInnings());
		root.put("tossWinner", match.getTossWinner());
		root.put("tossDecision", match.getTossDecision());
		root.put("currentStriker", match.getCurrentStriker());
		root.put("currentNonStriker", match.getCurrentNonStriker());
		root.put("currentBowler", match.getCurrentBowler());
		root.put("lastCompletedOverBowler", match.getLastCompletedOverBowler());
		root.put("targetScore", match.getTargetScore());
		root.put("result", match.getResult());

		if (match.getTargetScore() != null && match.getStatus() != MatchStatus.COMPLETED) {
			root.put("runsRequiredToWin", Math.max(0, match.getTargetScore() - match.getTeamBScore()));
		}

		Map<String, Object> scores = new LinkedHashMap<>();
		scores.put(match.getTeamA(), Map.of(
				"runs", match.getTeamAScore(),
				"wickets", match.getTeamAWickets(),
				"overs", match.getTeamAOvers(),
				"runRate", formatRunRate(match.getTeamAScore(), match.getTeamAOvers())));
		scores.put(match.getTeamB(), Map.of(
				"runs", match.getTeamBScore(),
				"wickets", match.getTeamBWickets(),
				"overs", match.getTeamBOvers(),
				"runRate", formatRunRate(match.getTeamBScore(), match.getTeamBOvers())));
		root.put("teamScores", scores);

		Map<Integer, List<Ball>> byInnings = new LinkedHashMap<>();
		for (Ball b : deliveries) {
			byInnings.computeIfAbsent(b.getInnings(), k -> new ArrayList<>()).add(b);
		}

		List<Map<String, Object>> inningsSummaries = new ArrayList<>();
		for (Map.Entry<Integer, List<Ball>> entry : byInnings.entrySet()) {
			int innings = entry.getKey();
			List<Ball> innBalls = entry.getValue();
			String battingTeam = (innings % 2 == 1) ? match.getTeamA() : match.getTeamB();
			String bowlingTeam = (innings % 2 == 1) ? match.getTeamB() : match.getTeamA();

			Map<String, Object> innMap = new LinkedHashMap<>();
			innMap.put("innings", innings);
			innMap.put("battingTeam", battingTeam);
			innMap.put("bowlingTeam", bowlingTeam);
			innMap.put("battingStats", computeBattingStats(innBalls));
			innMap.put("bowlingStats", computeBowlingStats(innBalls));
			inningsSummaries.add(innMap);
		}
		root.put("inningsScorecards", inningsSummaries);

		int startIdx = Math.max(0, deliveries.size() - RECENT_DELIVERIES_LIMIT);
		List<Map<String, Object>> recent = new ArrayList<>();
		for (int i = startIdx; i < deliveries.size(); i++) {
			Ball b = deliveries.get(i);
			Map<String, Object> dMap = new LinkedHashMap<>();
			dMap.put("innings", b.getInnings());
			dMap.put("overBall", b.getOverNumber() + "." + b.getBallNumber());
			dMap.put("batsman", b.getBatsman());
			dMap.put("bowler", b.getBowler());
			dMap.put("runsScored", b.getRunsScored());
			dMap.put("extras", b.getExtras());
			dMap.put("extraType", b.getExtraType());
			dMap.put("isWicket", b.isWicket());
			if (b.getWicketType() != null) {
				dMap.put("wicketType", b.getWicketType());
			}
			if (b.getCommentary() != null) {
				dMap.put("commentary", b.getCommentary());
			}
			recent.add(dMap);
		}
		root.put("recentDeliveries", recent);

		return objectMapper.writeValueAsString(root);
	}

	private static List<Map<String, Object>> computeBattingStats(List<Ball> balls) {
		Map<String, int[]> stats = new LinkedHashMap<>();
		Map<String, String> dismissal = new LinkedHashMap<>();

		for (Ball b : balls) {
			stats.putIfAbsent(b.getBatsman(), new int[4]); // [runs, balls, fours, sixes]
			if (b.getNonStriker() != null && !b.getNonStriker().isBlank()) {
				stats.putIfAbsent(b.getNonStriker(), new int[4]);
			}

			int[] row = stats.get(b.getBatsman());
			row[0] += b.getRunsScored();
			if (b.getExtraType() != ExtraType.WIDE) {
				row[1] += 1;
			}
			if (b.getRunsScored() == 4) {
				row[2] += 1;
			} else if (b.getRunsScored() == 6) {
				row[3] += 1;
			}

			if (b.isWicket()) {
				String outBatter = b.getDismissedBatsman() != null ? b.getDismissedBatsman() : b.getBatsman();
				dismissal.put(outBatter, b.getWicketType() != null ? b.getWicketType() : "OUT");
			}
		}

		List<Map<String, Object>> list = new ArrayList<>();
		for (Map.Entry<String, int[]> e : stats.entrySet()) {
			int[] row = e.getValue();
			double sr = row[1] > 0 ? (row[0] * 100.0) / row[1] : 0.0;
			Map<String, Object> item = new LinkedHashMap<>();
			item.put("batsman", e.getKey());
			item.put("runs", row[0]);
			item.put("balls", row[1]);
			item.put("fours", row[2]);
			item.put("sixes", row[3]);
			item.put("strikeRate", String.format(Locale.US, "%.1f", sr));
			item.put("status", dismissal.getOrDefault(e.getKey(), "not out"));
			list.add(item);
		}
		return list;
	}

	private static List<Map<String, Object>> computeBowlingStats(List<Ball> balls) {
		Map<String, int[]> stats = new LinkedHashMap<>(); // [legalBalls, runsConceded, wickets]
		for (Ball b : balls) {
			int[] row = stats.computeIfAbsent(b.getBowler(), k -> new int[3]);
			boolean isLegal = b.getExtraType() == ExtraType.NONE
					|| b.getExtraType() == ExtraType.BYE
					|| b.getExtraType() == ExtraType.LEG_BYE;
			if (isLegal) {
				row[0] += 1;
			}
			int bowlerRuns = b.getRunsScored()
					+ ((b.getExtraType() == ExtraType.WIDE || b.getExtraType() == ExtraType.NO_BALL)
							? b.getExtras()
							: 0);
			row[1] += bowlerRuns;
			if (b.isWicket() && !"RUN_OUT".equals(b.getWicketType())) {
				row[2] += 1;
			}
		}

		List<Map<String, Object>> list = new ArrayList<>();
		for (Map.Entry<String, int[]> e : stats.entrySet()) {
			int[] row = e.getValue();
			String overs = (row[0] / 6) + "." + (row[0] % 6);
			double econ = row[0] > 0 ? row[1] / (row[0] / 6.0) : 0.0;
			Map<String, Object> item = new LinkedHashMap<>();
			item.put("bowler", e.getKey());
			item.put("overs", overs);
			item.put("legalBalls", row[0]);
			item.put("runsConceded", row[1]);
			item.put("wickets", row[2]);
			item.put("economy", String.format(Locale.US, "%.2f", econ));
			list.add(item);
		}
		return list;
	}

	private static String formatRunRate(int runs, double overs) {
		int legalBalls = ScoringService.toTotalLegalBalls(overs);
		if (legalBalls <= 0) {
			return "0.00";
		}
		return String.format(Locale.US, "%.2f", runs / (legalBalls / 6.0));
	}
}
