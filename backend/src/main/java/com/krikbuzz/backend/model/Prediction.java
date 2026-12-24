package com.krikbuzz.backend.model;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Objects;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * MongoDB document representing a fan's prediction for a cricket match.
 */
@Document(collection = "predictions")
@CompoundIndex(
		name = "match_user_target_category_unique_idx",
		def = "{'matchId': 1, 'userId': 1, 'category': 1, 'targetInnings': 1, 'targetOverNumber': 1, 'targetSequenceNumber': 1}",
		unique = true)
public class Prediction {

	@Id
	private String id;

	@NotBlank(message = "Match ID is required")
	@Indexed
	private String matchId;

	@NotBlank(message = "User ID is required")
	@Indexed
	private String userId;

	@NotBlank(message = "Username is required")
	private String username;

	@NotNull(message = "Prediction category is required")
	private PredictionCategory category;

	private Integer targetInnings;

	private Integer targetOverNumber;

	private Long targetSequenceNumber;

	@NotBlank(message = "Predicted value is required")
	@Size(max = 100, message = "Predicted value must not exceed 100 characters")
	private String predictedValue;

	@NotNull(message = "Prediction status is required")
	private PredictionStatus status;

	@Min(value = 0, message = "Points awarded cannot be negative")
	private int pointsAwarded;

	@Size(max = 200, message = "Actual outcome must not exceed 200 characters")
	private String actualOutcome;

	private boolean evaluated;

	@NotNull(message = "Created timestamp is required")
	private Instant createdAt;

	private Instant evaluatedAt;

	public Prediction() {
		this.status = PredictionStatus.PENDING;
		this.pointsAwarded = 0;
		this.evaluated = false;
		this.createdAt = Instant.now();
	}

	public Prediction(
			String matchId,
			String userId,
			String username,
			PredictionCategory category,
			String predictedValue) {
		this();
		this.matchId = matchId;
		this.userId = userId;
		this.username = username;
		this.category = category;
		this.predictedValue = predictedValue == null ? null : predictedValue.trim();
	}

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getMatchId() {
		return matchId;
	}

	public void setMatchId(String matchId) {
		this.matchId = matchId;
	}

	public String getUserId() {
		return userId;
	}

	public void setUserId(String userId) {
		this.userId = userId;
	}

	public String getUsername() {
		return username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public PredictionCategory getCategory() {
		return category;
	}

	public void setCategory(PredictionCategory category) {
		this.category = category;
	}

	public Integer getTargetInnings() {
		return targetInnings;
	}

	public void setTargetInnings(Integer targetInnings) {
		this.targetInnings = targetInnings;
	}

	public Integer getTargetOverNumber() {
		return targetOverNumber;
	}

	public void setTargetOverNumber(Integer targetOverNumber) {
		this.targetOverNumber = targetOverNumber;
	}

	public Long getTargetSequenceNumber() {
		return targetSequenceNumber;
	}

	public void setTargetSequenceNumber(Long targetSequenceNumber) {
		this.targetSequenceNumber = targetSequenceNumber;
	}

	public String getPredictedValue() {
		return predictedValue;
	}

	public void setPredictedValue(String predictedValue) {
		this.predictedValue = predictedValue == null ? null : predictedValue.trim();
	}

	public PredictionStatus getStatus() {
		return status;
	}

	public void setStatus(PredictionStatus status) {
		this.status = status;
	}

	public int getPointsAwarded() {
		return pointsAwarded;
	}

	public void setPointsAwarded(int pointsAwarded) {
		this.pointsAwarded = pointsAwarded;
	}

	public String getActualOutcome() {
		return actualOutcome;
	}

	public void setActualOutcome(String actualOutcome) {
		this.actualOutcome = actualOutcome;
	}

	public boolean isEvaluated() {
		return evaluated;
	}

	public void setEvaluated(boolean evaluated) {
		this.evaluated = evaluated;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Instant getEvaluatedAt() {
		return evaluatedAt;
	}

	public void setEvaluatedAt(Instant evaluatedAt) {
		this.evaluatedAt = evaluatedAt;
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!(o instanceof Prediction other)) {
			return false;
		}
		return Objects.equals(id, other.id);
	}

	@Override
	public int hashCode() {
		return Objects.hash(id);
	}
}
