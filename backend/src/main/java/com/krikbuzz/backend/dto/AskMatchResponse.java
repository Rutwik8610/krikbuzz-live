package com.krikbuzz.backend.dto;

import java.time.Instant;

/**
 * Response payload containing the AI-generated answer grounded in match data.
 */
public record AskMatchResponse(
		String matchId,
		String question,
		String answer,
		String provider,
		String model,
		Instant answeredAt) {
}
