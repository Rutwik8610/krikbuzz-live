package com.krikbuzz.backend.dto;

/**
 * WebSocket broadcast envelope for real-time fan chat messages on {@code /ws/matches/{matchId}}.
 */
public record ChatWebSocketEvent(
		String eventType,
		ChatMessageResponse message) {

	public static ChatWebSocketEvent of(ChatMessageResponse message) {
		return new ChatWebSocketEvent("CHAT_MESSAGE", message);
	}
}
