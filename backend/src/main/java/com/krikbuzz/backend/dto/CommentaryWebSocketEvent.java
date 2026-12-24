package com.krikbuzz.backend.dto;

/**
 * WebSocket broadcast envelope for live delivery commentary updates on {@code /ws/matches/{matchId}}.
 */
public record CommentaryWebSocketEvent(
		String eventType,
		CommentaryResponse commentary) {

	public static CommentaryWebSocketEvent of(CommentaryResponse commentary) {
		return new CommentaryWebSocketEvent("COMMENTARY_UPDATE", commentary);
	}
}
