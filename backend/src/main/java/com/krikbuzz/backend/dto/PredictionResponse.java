package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.Prediction;
import com.krikbuzz.backend.model.PredictionCategory;
import com.krikbuzz.backend.model.PredictionStatus;
import java.time.Instant;

/**
 * Public response DTO representing a fan prediction and its evaluation outcome.
 */
public record PredictionResponse(
		String id,
		String matchId,
		String userId,
		String username,
		PredictionCategory category,
		Integer targetInnings,
		Integer targetOverNumber,
		Long targetSequenceNumber,
		String predictedValue,
		PredictionStatus status,
		int pointsAwarded,
		String actualOutcome,
		boolean evaluated,
		Instant createdAt,
		Instant evaluatedAt) {

	public static PredictionResponse from(Prediction prediction) {
		return new PredictionResponse(
				prediction.getId(),
				prediction.getMatchId(),
				prediction.getUserId(),
				prediction.getUsername(),
				prediction.getCategory(),
				prediction.getTargetInnings(),
				prediction.getTargetOverNumber(),
				prediction.getTargetSequenceNumber(),
				prediction.getPredictedValue(),
				prediction.getStatus(),
				prediction.getPointsAwarded(),
				prediction.getActualOutcome(),
				prediction.isEvaluated(),
				prediction.getCreatedAt(),
				prediction.getEvaluatedAt());
	}
}
