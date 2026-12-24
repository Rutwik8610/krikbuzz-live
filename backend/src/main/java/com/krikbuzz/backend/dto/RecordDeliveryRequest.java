package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.ExtraType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request payload for recording a single ball-by-ball delivery in a match.
 */
public record RecordDeliveryRequest(
		@NotBlank(message = "Batsman is required")
		@Size(min = 2, max = 100, message = "Batsman name must be between 2 and 100 characters")
		String batsman,

		@Size(max = 100, message = "Non-striker name must not exceed 100 characters")
		String nonStriker,

		@NotBlank(message = "Bowler is required")
		@Size(min = 2, max = 100, message = "Bowler name must be between 2 and 100 characters")
		String bowler,

		@Min(value = 0, message = "Runs scored cannot be negative")
		@Max(value = 6, message = "Runs scored cannot exceed 6")
		int runsScored,

		@Min(value = 0, message = "Extras cannot be negative")
		int extras,

		@NotNull(message = "Extra type is required")
		ExtraType extraType,

		boolean isWicket,

		@Size(max = 50, message = "Wicket type must not exceed 50 characters")
		String wicketType,

		@Size(max = 100, message = "Dismissed batsman must not exceed 100 characters")
		String dismissedBatsman,

		@Size(max = 500, message = "Commentary must not exceed 500 characters")
		String commentary) {

	public RecordDeliveryRequest(
			String batsman,
			String bowler,
			int runsScored,
			int extras,
			ExtraType extraType,
			boolean isWicket,
			String wicketType,
			String commentary) {
		this(batsman, null, bowler, runsScored, extras, extraType, isWicket, wicketType, null, commentary);
	}
}
