package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.MatchStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Available teams, players, live targets, and lock metadata for submitting predictions on a match.
 */
public record PredictionOptionsResponse(
		String matchId,
		String teamA,
		String teamB,
		List<String> players,
		MatchStatus matchStatus,
		Instant predictionDeadline,
		boolean predictionsLocked,
		int currentInnings,
		Long nextPredictableSequence,
		Integer nextPredictableOver,
		Integer nextPredictableOverInnings,
		Integer nextPredictableInnings,
		int powerplayOvers,
		Map<String, Integer> pointsConfig) {
}
