package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.InningsSummary;
import java.time.Instant;
import java.util.List;

/**
 * Public response DTO representing an innings summary with 3 key highlights.
 */
public record InningsSummaryResponse(
		String id,
		String matchId,
		int innings,
		String battingTeam,
		String summaryText,
		List<String> highlights,
		boolean aiGenerated,
		Instant createdAt) {

	public static InningsSummaryResponse from(InningsSummary summary) {
		return new InningsSummaryResponse(
				summary.getId(),
				summary.getMatchId(),
				summary.getInnings(),
				summary.getBattingTeam(),
				summary.getSummaryText(),
				summary.getHighlights() == null ? List.of() : List.copyOf(summary.getHighlights()),
				summary.isAiGenerated(),
				summary.getCreatedAt());
	}
}
