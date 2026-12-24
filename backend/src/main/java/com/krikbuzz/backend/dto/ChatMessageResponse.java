package com.krikbuzz.backend.dto;

import com.krikbuzz.backend.model.ChatMessage;
import java.time.Instant;

/**
 * Public response DTO representing a fan chat message.
 */
public record ChatMessageResponse(
		String id,
		String matchId,
		String senderId,
		String username,
		String content,
		Instant createdAt) {

	public static ChatMessageResponse from(ChatMessage message) {
		return new ChatMessageResponse(
				message.getId(),
				message.getMatchId(),
				message.getSenderId(),
				message.getUsername(),
				message.getContent(),
				message.getCreatedAt());
	}
}
