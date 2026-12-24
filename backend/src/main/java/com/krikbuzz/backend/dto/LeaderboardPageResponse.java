package com.krikbuzz.backend.dto;

import java.util.List;

/**
 * Paginated response for global and match-specific prediction leaderboards.
 */
public record LeaderboardPageResponse(
		String scope,
		String matchId,
		List<LeaderboardEntryResponse> content,
		int page,
		int size,
		long totalElements,
		int totalPages) {
}
