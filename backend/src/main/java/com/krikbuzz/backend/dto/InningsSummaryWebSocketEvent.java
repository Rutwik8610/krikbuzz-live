package com.krikbuzz.backend.dto;

import java.time.Instant;

/**
 * Real-time WebSocket event published when an AI innings summary is generated.
 */
public record InningsSummaryWebSocketEvent(
		String eventType,
		String matchId,
		InningsSummaryResponse summary,
		Instant timestamp) {

	public static InningsSummaryWebSocketEvent of(InningsSummaryResponse summary) {
		return new InningsSummaryWebSocketEvent(
				"INNINGS_SUMMARY_UPDATE",
				summary.matchId(),
				summary,
				Instant.now());
	}
}
