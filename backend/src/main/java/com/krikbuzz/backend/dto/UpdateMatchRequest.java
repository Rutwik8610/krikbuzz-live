package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.MatchType;
import com.krikbuzz.backend.model.TossDecision;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

/**
 * Request payload for editing an upcoming cricket match.
 */
public record UpdateMatchRequest(
		@NotBlank(message = "Team A is required")
		@Size(min = 2, max = 100, message = "Team A must be between 2 and 100 characters")
		String teamA,

		@NotBlank(message = "Team B is required")
		@Size(min = 2, max = 100, message = "Team B must be between 2 and 100 characters")
		String teamB,

		@NotBlank(message = "Venue is required")
		@Size(min = 2, max = 150, message = "Venue must be between 2 and 150 characters")
		String venue,

		@NotNull(message = "Match type is required")
		MatchType matchType,

		@Size(max = 100, message = "Toss winner must not exceed 100 characters")
		String tossWinner,

		TossDecision tossDecision,

		Instant predictionDeadline,

		List<String> teamAPlayers,

		List<String> teamBPlayers) {

	public UpdateMatchRequest(
			String teamA,
			String teamB,
			String venue,
			MatchType matchType,
			String tossWinner,
			TossDecision tossDecision) {
		this(teamA, teamB, venue, matchType, tossWinner, tossDecision, null, null, null);
	}
}
