package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.PredictionCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for submitting a fan prediction across match, innings, over, or ball scopes.
 */
public record SubmitPredictionRequest(
		@NotNull(message = "Prediction category is required")
		PredictionCategory category,

		@NotBlank(message = "Predicted value is required")
		@Size(max = 100, message = "Predicted value must not exceed 100 characters")
		String predictedValue,

		Integer targetInnings,

		Integer targetOverNumber,

		Long targetSequenceNumber) {

	public SubmitPredictionRequest(PredictionCategory category, String predictedValue) {
		this(category, predictedValue, null, null, null);
	}
}
