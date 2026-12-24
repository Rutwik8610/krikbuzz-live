package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.TossDecision;
import java.time.Instant;

/**
 * Public response DTO representing a cricket match.
 */
public record MatchResponse(
		String id,
		String teamA,
		String teamB,
		String venue,
		MatchType matchType,
		MatchStatus status,
		int teamAScore,
		int teamAWickets,
		double teamAOvers,
		int teamBScore,
		int teamBWickets,
		double teamBOvers,
		int currentInnings,
		String tossWinner,
		TossDecision tossDecision,
		String currentStriker,
		String currentNonStriker,
		String currentBowler,
		String lastCompletedOverBowler,
		Integer targetScore,
		String result,
		Instant createdAt) {

	public static MatchResponse from(Match match) {
		return new MatchResponse(
				match.getId(),
				match.getTeamA(),
				match.getTeamB(),
				match.getVenue(),
				match.getMatchType(),
				match.getStatus(),
				match.getTeamAScore(),
				match.getTeamAWickets(),
				match.getTeamAOvers(),
				match.getTeamBScore(),
				match.getTeamBWickets(),
				match.getTeamBOvers(),
				match.getCurrentInnings(),
				match.getTossWinner(),
				match.getTossDecision(),
				match.getCurrentStriker(),
				match.getCurrentNonStriker(),
				match.getCurrentBowler(),
				match.getLastCompletedOverBowler(),
				match.getTargetScore(),
				match.getResult(),
				match.getCreatedAt());
	}
}
