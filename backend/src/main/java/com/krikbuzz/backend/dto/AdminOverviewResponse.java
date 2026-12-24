package com.krikbuzz.backend.dto;

import java.util.List;

/**
 * Aggregated administrative dashboard overview metrics and recent match activity.
 */
public record AdminOverviewResponse(
		long totalMatches,
		long liveMatches,
		long upcomingMatches,
		long completedMatches,
		long cancelledMatches,
		long totalUsers,
		List<MatchResponse> recentMatches) {
}
