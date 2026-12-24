package com.krikbuzz.backend.websocket;

import com.krikbuzz.backend.dto.ChatMessageResponse;
import com.krikbuzz.backend.dto.CommentaryResponse;
import com.krikbuzz.backend.dto.MatchUpdateEvent;

/**
 * Publishes real-time match score, commentary, and fan chat updates to connected subscribers.
 */
public interface MatchUpdatePublisher {

	void publishMatchUpdate(MatchUpdateEvent event);

	void publishChatMessage(String matchId, ChatMessageResponse message);

	void publishCommentary(String matchId, CommentaryResponse commentary);
}
