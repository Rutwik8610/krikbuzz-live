package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.MatchStatus;
import java.time.Instant;

/**
 * Real-time WebSocket event published whenever a delivery is recorded for a match.
 */
public record MatchUpdateEvent(
		String matchId,
		int innings,
		MatchStatus status,
		BallResponse delivery,
		int teamAScore,
		int teamAWickets,
		double teamAOvers,
		int teamBScore,
		int teamBWickets,
		double teamBOvers,
		String currentStriker,
		String currentNonStriker,
		String currentBowler,
		String lastCompletedOverBowler,
		Integer targetScore,
		String result,
		Instant timestamp) {

	public MatchUpdateEvent(
			String matchId,
			int innings,
			MatchStatus status,
			BallResponse delivery,
			int teamAScore,
			int teamAWickets,
			double teamAOvers,
			int teamBScore,
			int teamBWickets,
			double teamBOvers,
			Instant timestamp) {
		this(matchId, innings, status, delivery, teamAScore, teamAWickets, teamAOvers,
				teamBScore, teamBWickets, teamBOvers, null, null, null, null, null, null, timestamp);
	}

	public static MatchUpdateEvent from(Match match, BallResponse delivery) {
		return new MatchUpdateEvent(
				match.getId(),
				match.getCurrentInnings(),
				match.getStatus(),
				delivery,
				match.getTeamAScore(),
				match.getTeamAWickets(),
				match.getTeamAOvers(),
				match.getTeamBScore(),
				match.getTeamBWickets(),
				match.getTeamBOvers(),
				match.getCurrentStriker(),
				match.getCurrentNonStriker(),
				match.getCurrentBowler(),
				match.getLastCompletedOverBowler(),
				match.getTargetScore(),
				match.getResult(),
				Instant.now());
	}
}
