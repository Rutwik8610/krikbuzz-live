package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.Ball;
import com.krikbuzz.backend.model.ExtraType;
import java.time.Instant;

/**
 * Public response DTO representing a recorded ball-by-ball delivery.
 */
public record BallResponse(
		String id,
		String matchId,
		int innings,
		int overNumber,
		int ballNumber,
		long sequenceNumber,
		String batsman,
		String bowler,
		int runsScored,
		int extras,
		ExtraType extraType,
		boolean isWicket,
		String wicketType,
		String commentary,
		Instant createdAt) {

	public static BallResponse from(Ball ball) {
		return new BallResponse(
				ball.getId(),
				ball.getMatchId(),
				ball.getInnings(),
				ball.getOverNumber(),
				ball.getBallNumber(),
				ball.getSequenceNumber(),
				ball.getBatsman(),
				ball.getBowler(),
				ball.getRunsScored(),
				ball.getExtras(),
				ball.getExtraType(),
				ball.isWicket(),
				ball.getWicketType(),
				ball.getCommentary(),
				ball.getCreatedAt());
	}
}
