package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.CommentaryEntry;
import java.time.Instant;

/**
 * Public response DTO representing a live commentary entry for a delivery.
 */
public record CommentaryResponse(
		String id,
		String matchId,
		String deliveryId,
		long sequenceNumber,
		int innings,
		int overNumber,
		int ballNumber,
		String commentaryText,
		boolean aiGenerated,
		Instant createdAt) {

	public static CommentaryResponse from(CommentaryEntry entry) {
		return new CommentaryResponse(
				entry.getId(),
				entry.getMatchId(),
				entry.getDeliveryId(),
				entry.getSequenceNumber(),
				entry.getInnings(),
				entry.getOverNumber(),
				entry.getBallNumber(),
				entry.getCommentaryText(),
				entry.isAiGenerated(),
				entry.getCreatedAt());
	}
}
