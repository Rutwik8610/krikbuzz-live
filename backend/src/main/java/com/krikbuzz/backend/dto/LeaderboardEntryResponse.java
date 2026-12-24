package com.krikbuzz.backend.dto;

/**
 * Ranked entry on the global or match-specific fan prediction leaderboard.
 */
public record LeaderboardEntryResponse(
		int rank,
		String userId,
		String username,
		int points,
		int correctPredictions,
		int totalPredictions) {
}
